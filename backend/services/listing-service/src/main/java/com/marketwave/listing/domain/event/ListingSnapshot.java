package com.marketwave.listing.domain.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Everything a read model needs to show and filter an ad, with taxonomy names resolved, so
 * consumers never call back into listing-service (event-carried state transfer).
 */
public record ListingSnapshot(
        UUID adId,
        String slug,
        UUID ownerId,
        UUID storeId,
        String status,
        String title,
        String description,
        int categoryId,
        String categorySlug,
        String categoryName,
        int brandId,
        String brandSlug,
        String brandName,
        int modelId,
        String modelSlug,
        String modelName,
        Integer bodyTypeId,
        String bodyTypeSlug,
        String bodyTypeName,
        int manufactureYear,
        Integer registrationYear,
        Integer mileageKm,
        String fuelType,
        String transmission,
        String condition,
        Integer engineCc,
        String color,
        List<String> features,
        BigDecimal price,
        String currency,
        boolean negotiable,
        String country,
        String city,
        BigDecimal latitude,
        BigDecimal longitude,
        String coverImageUrl,
        List<String> imageUrls,
        Instant publishedAt,
        Instant expiresAt,
        // IN_STOCK or PRE_ORDER; a pre-order also has the month it should arrive ("2027-03") and where from.
        String availability,
        String expectedArrival,
        String originCountry) {
}
