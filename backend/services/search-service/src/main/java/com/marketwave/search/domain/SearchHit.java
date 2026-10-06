package com.marketwave.search.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One result: what a result card shows, plus its position for the map view. Positions of
 * ads without their own coordinates are their city centre. {@code distanceKm} is set when
 * searching near a place.
 */
public record SearchHit(
        UUID id,
        String slug,
        String title,
        BigDecimal price,
        String currency,
        boolean negotiable,
        String brand,
        String model,
        int manufactureYear,
        Integer mileageKm,
        String fuelType,
        String transmission,
        String condition,
        String city,
        String country,
        Double latitude,
        Double longitude,
        String coverImageUrl,
        int photoCount,
        UUID storeId,
        Instant publishedAt,
        BigDecimal distanceKm,
        String availability,
        PreOrder preOrder) {

    /**
     * A pre-order ad: the month it should arrive ("2027-03"), where from, and, once the dealer
     * or a buyer has touched it, how many of its places are taken and whether it still takes
     * registrations.
     */
    public record PreOrder(String expectedArrival, String originCountry, Integer places, Integer registered, Boolean open) {
    }
}
