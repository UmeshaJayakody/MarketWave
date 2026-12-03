package com.marketwave.assistant.infrastructure.clients;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Every call to another service behind that service's circuit breaker ("search", "rental"...).
 * A failed or refused call is empty: the assistant says it couldn't look, rather than failing.
 */
@Component
public class Guarded {

    private static final Logger log = LoggerFactory.getLogger(Guarded.class);

    private final CircuitBreakerFactory<?, ?> breakers;

    public Guarded(CircuitBreakerFactory<?, ?> breakers) {
        this.breakers = breakers;
    }

    public <T> Optional<T> call(String service, Supplier<T> call) {
        return breakers.create(service).run(() -> Optional.ofNullable(call.get()), error -> {
            log.debug("{} lookup failed: {}", service, error.toString());
            return Optional.empty();
        });
    }
}
