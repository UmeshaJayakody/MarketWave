package com.marketwave.commons.ai;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class AiGuardTest {

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

    private AiGuard guard(Duration timeout, int maxConcurrent) {
        return new AiGuard(new AiProperties(timeout, Duration.ofSeconds(10), maxConcurrent, 50, 4,
                Duration.ofMinutes(1), 768), meters);
    }

    private double count(String operation, String outcome) {
        return meters.counter("marketwave.ai.calls", "operation", operation, "outcome", outcome).count();
    }

    @Test
    void passesTheAnswerThrough() {
        assertThat(guard(Duration.ofSeconds(1), 2).call("op", () -> "answer")).contains("answer");
        assertThat(count("op", "success")).isEqualTo(1);
    }

    @Test
    void aFailingCallFallsBackInsteadOfThrowing() {
        Optional<String> result = guard(Duration.ofSeconds(1), 2).call("op", () -> {
            throw new IllegalStateException("model down");
        });
        assertThat(result).isEmpty();
        assertThat(count("op", "error")).isEqualTo(1);
    }

    @Test
    void stopsWaitingAtTheTimeout() {
        long started = System.nanoTime();
        Optional<String> result = guard(Duration.ofMillis(100), 2).call("slow", () -> {
            sleep(5_000);
            return "late";
        });
        assertThat(result).isEmpty();
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(2));
        assertThat(count("slow", "timeout")).isEqualTo(1);
    }

    @Test
    void afterRepeatedFailuresTheCircuitOpensAndTheModelIsNotCalled() {
        AiGuard guard = guard(Duration.ofSeconds(1), 2);
        AtomicInteger calls = new AtomicInteger();
        for (int i = 0; i < 10; i++) {
            guard.call("flaky", () -> {
                calls.incrementAndGet();
                throw new IllegalStateException("model down");
            });
        }
        assertThat(guard.circuitBreakers().circuitBreaker("flaky").getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(calls.get()).isEqualTo(4);
        assertThat(count("flaky", "circuit-open")).isEqualTo(6);
        // Other operations have their own circuit.
        assertThat(guard.call("other", () -> "fine")).contains("fine");
    }

    @Test
    void turnsCallsAwayWhenTooManyAreInFlight() throws Exception {
        AiGuard guard = guard(Duration.ofSeconds(5), 1);
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        List<Optional<String>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(1)) {
            Future<Optional<String>> first = pool.submit(() -> guard.call("busy", () -> {
                inside.countDown();
                await(release);
                return "first";
            }));
            inside.await();
            results.add(guard.call("busy", () -> "second"));
            release.countDown();
            results.add(first.get());
        }
        assertThat(results).containsExactly(Optional.empty(), Optional.of("first"));
        assertThat(count("busy", "busy")).isEqualTo(1);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
