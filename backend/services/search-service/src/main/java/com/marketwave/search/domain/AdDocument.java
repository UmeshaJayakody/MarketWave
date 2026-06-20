package com.marketwave.search.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A live ad as the read model stores it: denormalized, with its location resolved. */
public record AdDocument(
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
        GeoPoint location,
        LocationSource locationSource,
        String coverImageUrl,
        int photoCount,
        Instant publishedAt,
        Instant expiresAt) {

    public enum LocationSource {
        /** The seller's own coordinates. */
        AD,
        /** The centre of the ad's city, from the gazetteer. */
        CITY
    }

    public AdDocument {
        features = features == null ? List.of() : List.copyOf(features);
    }
}
