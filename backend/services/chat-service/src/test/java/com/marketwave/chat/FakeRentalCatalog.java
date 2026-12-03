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

/** Stands in for rental-service: tests add the vehicles and trip buses people may ask about. */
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
    private final Map<UUID, ChatableRental> buses = new ConcurrentHashMap<>();

    public ChatableRental add(UUID ownerId, boolean available) {
        UUID id = UUID.randomUUID();
        ChatableRental vehicle = new ChatableRental(id, "toyota-axio-kandy-" + id.toString().substring(0, 6),
                "Toyota Axio 2018 hybrid", ownerId, "Hill Country Rentals", null, new BigDecimal("8000.00"), available);
        vehicles.put(id, vehicle);
        return vehicle;
    }

    public ChatableRental addBus(UUID operatorId, boolean available) {
        UUID id = UUID.randomUUID();
        ChatableRental bus = new ChatableRental(id, "hill-rider-kandy-" + id.toString().substring(0, 6),
                "Hill Rider luxury coach", operatorId, "Hill Country Tours", null, new BigDecimal("180.00"), available);
        buses.put(id, bus);
        return bus;
    }

    @Override
    public Optional<ChatableRental> find(UUID vehicleId) {
        return Optional.ofNullable(vehicles.get(vehicleId));
    }

    @Override
    public Optional<ChatableRental> findTripBus(UUID busId) {
        return Optional.ofNullable(buses.get(busId));
    }
}
