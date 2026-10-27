package com.marketwave.search.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * What a buyer is looking for. Taxonomy filters are slugs ({@code brand=toyota}) and enum
 * filters are names ({@code fuelType=HYBRID}), the same values the read model stores, so
 * a saved search can be matched against new ads column by column.
 */
public record SearchCriteria(
        String text,
        String country,
        String category,
        String brand,
        String model,
        String bodyType,
        String fuelType,
        String transmission,
        String condition,
        Integer yearMin,
        Integer yearMax,
        BigDecimal priceMin,
        BigDecimal priceMax,
        Integer mileageMax,
        String city,
        GeoPoint near,
        Integer radiusKm,
        UUID storeId,
        String availability) {

    public static final int MAX_TEXT_LENGTH = 200;
    public static final int MAX_RADIUS_KM = 500;

    public SearchCriteria {
        if (text != null && text.length() > MAX_TEXT_LENGTH) {
            throw new BadRequestException("SEARCH_TEXT_TOO_LONG", "Keep keywords under " + MAX_TEXT_LENGTH + " characters");
        }
        if (yearMin != null && yearMax != null && yearMin > yearMax) {
            throw new BadRequestException("INVALID_RANGE", "The minimum year is after the maximum year",
                    Map.of("field", "year"));
        }
        if (priceMin != null && priceMax != null && priceMin.compareTo(priceMax) > 0) {
            throw new BadRequestException("INVALID_RANGE", "The minimum price is above the maximum price",
                    Map.of("field", "price"));
        }
        if ((near == null) != (radiusKm == null)) {
            throw new IllegalArgumentException("A location needs a radius and a radius needs a location");
        }
        if (radiusKm != null && (radiusKm < 1 || radiusKm > MAX_RADIUS_KM)) {
            throw new BadRequestException("INVALID_RADIUS", "The radius must be between 1 and " + MAX_RADIUS_KM + " km");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean hasText() {
        return text != null && !text.isBlank();
    }

    public boolean hasLocation() {
        return near != null;
    }

    /** The criteria without one dimension (and what depends on it), for counting that facet. */
    public SearchCriteria without(Facet facet) {
        Builder copy = toBuilder();
        switch (facet) {
            case CATEGORY -> copy.category(null).bodyType(null);
            case BRAND -> copy.brand(null).model(null);
            case MODEL -> copy.model(null);
            case BODY_TYPE -> copy.bodyType(null);
            case FUEL_TYPE -> copy.fuelType(null);
            case TRANSMISSION -> copy.transmission(null);
            case CONDITION -> copy.condition(null);
        }
        return copy.build();
    }

    public Builder toBuilder() {
        return new Builder().text(text).country(country).category(category).brand(brand).model(model)
                .bodyType(bodyType).fuelType(fuelType).transmission(transmission).condition(condition)
                .yearMin(yearMin).yearMax(yearMax).priceMin(priceMin).priceMax(priceMax).mileageMax(mileageMax)
                .city(city).near(near, radiusKm).storeId(storeId).availability(availability);
    }

    /** Builds criteria step by step; blank strings count as "not set". */
    public static final class Builder {

        private String text;
        private String country;
        private String category;
        private String brand;
        private String model;
        private String bodyType;
        private String fuelType;
        private String transmission;
        private String condition;
        private Integer yearMin;
        private Integer yearMax;
        private BigDecimal priceMin;
        private BigDecimal priceMax;
        private Integer mileageMax;
        private String city;
        private GeoPoint near;
        private Integer radiusKm;
        private UUID storeId;
        private String availability;

        private Builder() {
        }

        private static String clean(String value) {
            return value == null || value.isBlank() ? null : value.trim();
        }

        public Builder text(String value) {
            text = clean(value);
            return this;
        }

        public Builder country(String value) {
            country = clean(value);
            return this;
        }

        public Builder category(String value) {
            category = clean(value);
            return this;
        }

        public Builder brand(String value) {
            brand = clean(value);
            return this;
        }

        public Builder model(String value) {
            model = clean(value);
            return this;
        }

        public Builder bodyType(String value) {
            bodyType = clean(value);
            return this;
        }

        public Builder fuelType(String value) {
            fuelType = clean(value);
            return this;
        }

        public Builder transmission(String value) {
            transmission = clean(value);
            return this;
        }

        public Builder condition(String value) {
            condition = clean(value);
            return this;
        }

        public Builder yearMin(Integer value) {
            yearMin = value;
            return this;
        }

        public Builder yearMax(Integer value) {
            yearMax = value;
            return this;
        }

        public Builder priceMin(BigDecimal value) {
            priceMin = value;
            return this;
        }

        public Builder priceMax(BigDecimal value) {
            priceMax = value;
            return this;
        }

        public Builder mileageMax(Integer value) {
            mileageMax = value;
            return this;
        }

        public Builder city(String value) {
            city = clean(value);
            return this;
        }

        public Builder near(GeoPoint point, Integer radius) {
            near = point;
            radiusKm = point == null ? null : radius;
            return this;
        }

        public Builder storeId(UUID value) {
            storeId = value;
            return this;
        }

        public Builder availability(String value) {
            availability = clean(value);
            return this;
        }

        public SearchCriteria build() {
            return new SearchCriteria(text, country, category, brand, model, bodyType, fuelType, transmission,
                    condition, yearMin, yearMax, priceMin, priceMax, mileageMax, city, near, radiusKm, storeId,
                    availability);
        }
    }
}
