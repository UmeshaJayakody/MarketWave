package com.marketwave.search.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.util.Locale;

public enum SortOrder {
    /** Best text match first; only meaningful with keywords. */
    RELEVANCE,
    NEWEST,
    PRICE_LOW,
    PRICE_HIGH,
    YEAR_NEWEST,
    MILEAGE_LOW,
    /** Closest first; only meaningful with a location. */
    NEAREST;

    /** Falls back to NEWEST when the order needs input the criteria do not have. */
    public SortOrder effectiveFor(SearchCriteria criteria) {
        if (this == RELEVANCE && !criteria.hasText()) {
            return NEWEST;
        }
        if (this == NEAREST && !criteria.hasLocation()) {
            return NEWEST;
        }
        return this;
    }

    /**
     * Accepts the API form ({@code PRICE_LOW}) and the URL form ({@code price-low}). Without a
     * value: relevance for keyword searches, newest otherwise.
     */
    public static SortOrder parse(String value, SearchCriteria criteria) {
        if (value == null || value.isBlank()) {
            return criteria.hasText() ? RELEVANCE : NEWEST;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_')).effectiveFor(criteria);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("INVALID_SORT", "Unknown sort order: " + value);
        }
    }
}
