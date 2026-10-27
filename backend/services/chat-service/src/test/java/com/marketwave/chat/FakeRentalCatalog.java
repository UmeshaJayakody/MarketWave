package com.marketwave.chat;

import com.marketwave.chat.application.port.RentalCatalog;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Stands in for rental-service: tests add the vehicles renters may ask about. */
public class FakeRentalCatalog implements RentalCatalog {

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {
        @Bean
        @Primary
        FakeRentalCatalog fakeRentalCatalog() {
            return new FakeRentalCatalog();
        }
    }

    private final Map<UUID, ChatableRental> vehicles = new ConcurrentHashMap<>();

    public ChatableRental add(UUID ownerId, boolean available) {
        UUID id = UUID.randomUUID();
        ChatableRental vehicle = new ChatableRental(id, "toyota-axio-kandy-" + id.toString().substring(0, 6),
                "Toyota Axio 2018 hybrid", ownerId, "Hill Country Rentals", null, new BigDecimal("8000.00"), available);
        vehicles.put(id, vehicle);
        return vehicle;
    }

    @Override
    public Optional<ChatableRental> find(UUID vehicleId) {
        return Optional.ofNullable(vehicles.get(vehicleId));
    }
}
