package com.marketwave.search.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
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
        Instant expiresAt,
        String availability,
        LocalDate expectedArrival,
        String originCountry) {

    public static final String IN_STOCK = "IN_STOCK";
    public static final String PRE_ORDER = "PRE_ORDER";

    public enum LocationSource {
        /** The seller's own coordinates. */
        AD,
        /** The centre of the ad's city, from the gazetteer. */
        CITY
    }

    /** How much of the seller's description goes into the vector; the start says the most. */
    static final int EMBEDDED_DESCRIPTION_LENGTH = 1500;

    public AdDocument {
        features = features == null ? List.of() : List.copyOf(features);
        availability = availability == null ? IN_STOCK : availability;
    }

    /**
     * The text whose meaning semantic search compares with queries: what the vehicle is, then
     * how the seller describes it. Prices and places are left out: those are filters, and
     * would only blur what the text is about.
     */
    public String embeddingInput() {
        StringBuilder text = new StringBuilder();
        text.append(manufactureYear).append(' ').append(brandName).append(' ').append(modelName);
        if (bodyTypeName != null) {
            text.append(", ").append(bodyTypeName.toLowerCase(Locale.ROOT));
        }
        for (String detail : new String[] {fuelType, transmission, condition}) {
            if (detail != null) {
                text.append(", ").append(detail.toLowerCase(Locale.ROOT).replace('_', ' '));
            }
        }
        text.append(". ").append(title).append('.');
        if (categoryName != null) {
            text.append(' ').append(categoryName).append('.');
        }
        if (!features.isEmpty()) {
            text.append(" Features: ").append(String.join(", ", features).toLowerCase(Locale.ROOT).replace('_', ' ')).append('.');
        }
        if (description != null && !description.isBlank()) {
            String about = description.strip();
            text.append(' ').append(about.length() <= EMBEDDED_DESCRIPTION_LENGTH ? about
                    : about.substring(0, EMBEDDED_DESCRIPTION_LENGTH));
        }
        return text.toString();
    }
}
