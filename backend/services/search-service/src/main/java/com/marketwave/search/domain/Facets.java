package com.marketwave.search.domain;

import java.util.List;

/** Counts per filter value for the current search, plus the total number of matching ads. */
public record Facets(
        long total,
        List<FacetValue> category,
        List<FacetValue> brand,
        List<FacetValue> model,
        List<FacetValue> bodyType,
        List<FacetValue> fuelType,
        List<FacetValue> transmission,
        List<FacetValue> condition) {

    /** One entry: the filter value (a slug or enum name), a display label where there is one, and the count. */
    public record FacetValue(String value, String label, long count) {
    }
}
