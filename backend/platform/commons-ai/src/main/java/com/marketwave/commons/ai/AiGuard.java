package com.marketwave.commons.ai;

import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Every call to a model goes through here. A model is the slowest and least reliable thing a
 * request can touch, and nothing in MarketWave needs one to work: each caller has a fallback
 * (keyword search, the rule-based parser, a template). So a call is
 * <ul>
 *   <li>turned away at once while its circuit is open (the model failed recently),</li>
 *   <li>turned away when too many are already in flight (a bulkhead: a slow model cannot use
 *       up every request thread),</li>
 *   <li>abandoned after a timeout,</li>
 * </ul>
 * and in each of those cases, or when the call throws, the caller gets an empty result and
 * uses its fallback. Each operation ("search.embed-query", ...) has its own circuit and
 * bulkhead, so trouble with one does not stop the others.
 */
public class AiGuard {

    private static final Logger log = LoggerFactory.getLogger(AiGuard.class);

    private final AiProperties properties;
    private final CircuitBreakerRegistry breakers;
    private final BulkheadRegistry bulkheads;
    private final MeterRegistry meters;
    // Calls run on their own virtual thread so the caller can stop waiting at the timeout.
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public AiGuard(AiProperties properties, MeterRegistry meters) {
        this.properties = properties;
        this.meters = meters == null ? Metrics.globalRegistry : meters;
        this.breakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .failureRateThreshold(properties.failureRateThreshold())
                .minimumNumberOfCalls(properties.minimumCalls())
                .slidingWindowSize(Math.max(10, properties.minimumCalls()))
                .waitDurationInOpenState(properties.openFor())
                .permittedNumberOfCallsInHalfOpenState(2)
                .build());
        this.bulkheads = BulkheadRegistry.of(BulkheadConfig.custom()
                .maxConcurrentCalls(properties.maxConcurrentCalls())
                .maxWaitDuration(Duration.ZERO)
                .build());
    }

    public CircuitBreakerRegistry circuitBreakers() {
        return breakers;
    }

    public BulkheadRegistry bulkheads() {
        return bulkheads;
    }

    /** An interactive call: someone is waiting for the answer. */
    public <T> Optional<T> call(String operation, Supplier<T> call) {
        return call(operation, properties.timeout(), call);
    }

    /** A background call (a scheduled job), which may take longer. */
    public <T> Optional<T> callInBackground(String operation, Supplier<T> call) {
        return call(operation, properties.backgroundTimeout(), call);
    }

    public <T> Optional<T> call(String operation, Duration timeout, Supplier<T> call) {
        CircuitBreaker breaker = breakers.circuitBreaker(operation);
        if (!breaker.tryAcquirePermission()) {
            return fallback(operation, "circuit-open", null);
        }
        Bulkhead bulkhead = bulkheads.bulkhead(operation);
        if (!bulkhead.tryAcquirePermission()) {
            breaker.releasePermission();
            return fallback(operation, "busy", null);
        }
        long started = System.nanoTime();
        Future<T> future = executor.submit(call::get);
        try {
            T result = future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            breaker.onSuccess(System.nanoTime() - started, TimeUnit.NANOSECONDS);
            meters.counter("marketwave.ai.calls", "operation", operation, "outcome", "success").increment();
            return Optional.ofNullable(result);
        } catch (TimeoutException e) {
            future.cancel(true);
            breaker.onError(System.nanoTime() - started, TimeUnit.NANOSECONDS, e);
            return fallback(operation, "timeout", null);
        } catch (ExecutionException e) {
            breaker.onError(System.nanoTime() - started, TimeUnit.NANOSECONDS, e.getCause());
            return fallback(operation, "error", e.getCause());
        } catch (InterruptedException e) {
            future.cancel(true);
            breaker.releasePermission();
            Thread.currentThread().interrupt();
            return fallback(operation, "interrupted", null);
        } finally {
            bulkhead.onComplete();
        }
    }

    /**
     * A streamed answer, its parts sent as they come (an assistant's reply), behind the same
     * circuit and bulkhead as a call. It must send something within {@code idle} of starting and
     * of each part, and is cut at {@code total}. Turned away, or failing before its first part,
     * the caller gets {@code fallback} instead; a failure after the first part ends the stream
     * with the error, since what was sent can't be taken back. Either way it counts against the
     * circuit. A caller who stops listening (closes the page) frees the slot and counts as neither.
     */
    public <T> Flux<T> stream(String operation, Duration idle, Duration total, Supplier<Flux<T>> call,
                              Supplier<Flux<T>> fallback) {
        return Flux.defer(() -> {
            CircuitBreaker breaker = breakers.circuitBreaker(operation);
            if (!breaker.tryAcquirePermission()) {
                count(operation, "circuit-open");
                return fallback.get();
            }
            Bulkhead bulkhead = bulkheads.bulkhead(operation);
            if (!bulkhead.tryAcquirePermission()) {
                breaker.releasePermission();
                count(operation, "busy");
                return fallback.get();
            }
            long started = System.nanoTime();
            AtomicBoolean sent = new AtomicBoolean();
            AtomicBoolean settled = new AtomicBoolean();
            return Flux.defer(call)
                    .timeout(idle)
                    .take(total)
                    .doOnNext(part -> sent.set(true))
                    .doOnComplete(() -> {
                        if (settled.compareAndSet(false, true)) {
                            breaker.onSuccess(System.nanoTime() - started, TimeUnit.NANOSECONDS);
                            count(operation, "success");
                        }
                    })
                    .onErrorResume(error -> {
                        if (settled.compareAndSet(false, true)) {
                            breaker.onError(System.nanoTime() - started, TimeUnit.NANOSECONDS, error);
                        }
                        boolean timedOut = error instanceof TimeoutException;
                        if (sent.get()) {
                            count(operation, timedOut ? "timeout" : "error");
                            log.warn("AI stream {} failed part-way: {}", operation, error.toString());
                            return Flux.error(error);
                        }
                        fallback(operation, timedOut ? "timeout" : "error", timedOut ? null : error);
                        return fallback.get();
                    })
                    .doOnCancel(() -> {
                        if (settled.compareAndSet(false, true)) {
                            breaker.releasePermission();
                        }
                    })
                    .doFinally(signal -> bulkhead.onComplete());
        });
    }

    private void count(String operation, String outcome) {
        meters.counter("marketwave.ai.calls", "operation", operation, "outcome", outcome).increment();
    }

    private <T> Optional<T> fallback(String operation, String reason, Throwable cause) {
        meters.counter("marketwave.ai.calls", "operation", operation, "outcome", reason).increment();
        if (cause != null) {
            log.warn("AI call {} failed, using the fallback: {}", operation, cause.toString());
        } else {
            log.debug("AI call {} skipped ({}), using the fallback", operation, reason);
        }
        return Optional.empty();
    }
}
