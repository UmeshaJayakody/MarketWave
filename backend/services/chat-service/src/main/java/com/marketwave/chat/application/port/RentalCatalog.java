package com.marketwave.chat.application.port;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Looks up a vehicle for rent, or a trip bus, someone wants to ask its owner about (rental-service owns them). */
public interface RentalCatalog {

    /**
     * @param available on the search and taking requests
     * @param dailyRate for a trip bus, its rate per kilometre
     */
    record ChatableRental(UUID id, String slug, String title, UUID ownerId, String ownerName, String imageUrl,
                          BigDecimal dailyRate, boolean available) {
    }

    /**
     * Empty when there is no such vehicle. Throws
     * {@link com.marketwave.commons.core.error.DependencyUnavailableException} when rental-service
     * cannot answer.
     */
    Optional<ChatableRental> find(UUID vehicleId);

    /** A trip bus, its operator as the owner. Empty and failures as for {@link #find}. */
    Optional<ChatableRental> findTripBus(UUID busId);
}
