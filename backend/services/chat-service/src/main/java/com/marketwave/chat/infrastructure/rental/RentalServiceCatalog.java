package com.marketwave.chat.infrastructure.rental;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.marketwave.chat.application.port.RentalCatalog;
import com.marketwave.commons.core.error.DependencyUnavailableException;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * The rental vehicle someone is asking about, from rental-service's public lookup, through
 * Eureka and behind the "rental" circuit breaker, like the ad lookup. Called once per new
 * conversation, never per message.
 */
public class RentalServiceCatalog implements RentalCatalog {

    @HttpExchange("/api/v1/rentals/vehicles")
    public interface RentalVehiclesApi {

        @JsonIgnoreProperties(ignoreUnknown = true)
        record VehicleRef(UUID id, UUID ownerId, String title, String slug, String imageUrl, BigDecimal dailyRate,
                          String ownerName, boolean available) {
        }

        @GetExchange("/by-id/{vehicleId}")
        VehicleRef vehicle(@PathVariable UUID vehicleId);
    }

    private final RentalVehiclesApi api;
    private final CircuitBreaker circuitBreaker;

    public RentalServiceCatalog(RentalVehiclesApi api, CircuitBreakerFactory<?, ?> circuitBreakers) {
        this.api = api;
        this.circuitBreaker = circuitBreakers.create("rental");
    }

    @Override
    public Optional<ChatableRental> find(UUID vehicleId) {
        return circuitBreaker.run(() -> lookup(vehicleId), failure -> {
            throw new DependencyUnavailableException("RENTAL_UNAVAILABLE",
                    "Messaging is unavailable for a moment. Please try again shortly.");
        });
    }

    private Optional<ChatableRental> lookup(UUID vehicleId) {
        try {
            RentalVehiclesApi.VehicleRef vehicle = api.vehicle(vehicleId);
            return Optional.of(new ChatableRental(vehicle.id(), vehicle.slug(), vehicle.title(), vehicle.ownerId(),
                    vehicle.ownerName(), vehicle.imageUrl(), vehicle.dailyRate(), vehicle.available()));
        } catch (HttpClientErrorException.NotFound e) {
            // No such vehicle: a normal answer, not a failure for the breaker.
            return Optional.empty();
        }
    }
}
