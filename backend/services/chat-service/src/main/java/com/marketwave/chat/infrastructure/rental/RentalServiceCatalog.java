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
import java.util.function.Supplier;

/**
 * The rental vehicle or trip bus someone is asking about, from rental-service's public lookups,
 * through Eureka and behind the "rental" circuit breaker, like the ad lookup. Called once per
 * new conversation, never per message.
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

    @HttpExchange("/api/v1/rentals/trip-buses")
    public interface TripBusesApi {

        @JsonIgnoreProperties(ignoreUnknown = true)
        record BusRef(UUID id, UUID ownerId, String name, String slug, String imageUrl, BigDecimal perKmRate,
                      String operatorName, boolean available) {
        }

        @GetExchange("/by-id/{busId}")
        BusRef bus(@PathVariable UUID busId);
    }

    private final RentalVehiclesApi api;
    private final TripBusesApi buses;
    private final CircuitBreaker circuitBreaker;

    public RentalServiceCatalog(RentalVehiclesApi api, TripBusesApi buses, CircuitBreakerFactory<?, ?> circuitBreakers) {
        this.api = api;
        this.buses = buses;
        this.circuitBreaker = circuitBreakers.create("rental");
    }

    @Override
    public Optional<ChatableRental> find(UUID vehicleId) {
        return guarded(() -> {
            RentalVehiclesApi.VehicleRef vehicle = api.vehicle(vehicleId);
            return new ChatableRental(vehicle.id(), vehicle.slug(), vehicle.title(), vehicle.ownerId(), vehicle.ownerName(),
                    vehicle.imageUrl(), vehicle.dailyRate(), vehicle.available());
        });
    }

    @Override
    public Optional<ChatableRental> findTripBus(UUID busId) {
        return guarded(() -> {
            TripBusesApi.BusRef bus = buses.bus(busId);
            return new ChatableRental(bus.id(), bus.slug(), bus.name(), bus.ownerId(), bus.operatorName(), bus.imageUrl(),
                    bus.perKmRate(), bus.available());
        });
    }

    private Optional<ChatableRental> guarded(Supplier<ChatableRental> lookup) {
        return circuitBreaker.run(() -> {
            try {
                return Optional.of(lookup.get());
            } catch (HttpClientErrorException.NotFound e) {
                // No such vehicle or bus: a normal answer, not a failure for the breaker.
                return Optional.empty();
            }
        }, failure -> {
            throw new DependencyUnavailableException("RENTAL_UNAVAILABLE",
                    "Messaging is unavailable for a moment. Please try again shortly.");
        });
    }
}
