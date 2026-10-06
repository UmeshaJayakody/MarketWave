package com.marketwave.search.application;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Search's own reading of the ad snapshot in listing events (tolerant reader): only the
 * fields it uses, unknown ones ignored, so listing-service can add fields without
 * coordinating a release with this service.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ListingSnapshot(
        UUID adId,
        String slug,
        UUID ownerId,
        UUID storeId,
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
        // IN_STOCK or PRE_ORDER (absent in events from before pre-orders); a pre-order's month ("2027-03") and origin.
        String availability,
        String expectedArrival,
        String originCountry) {
}
