package com.marketwave.search.application;

import com.marketwave.search.domain.Facets.FacetValue;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.SortOrder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Response shapes of the search API. */
public final class SearchViews {

    private SearchViews() {
    }

    public enum MatchMode {
        /** Full-text match on the keywords. */
        EXACT,
        /** Nothing matched exactly; results are close spellings (typo tolerance). Pass match=fuzzy for further pages. */
        FUZZY
    }

    public record SearchResult(List<SearchHit> items, String nextCursor, SortOrder sort, MatchMode match) {
    }

    /** "Toyota Aqua (12)", or a whole make when {@code model} is null. */
    public record Suggestion(String label, String brand, String model, long count) {
    }

    public record Suggestions(List<Suggestion> items) {
    }

    /** Home-page numbers: live ads in total, per category and for the busiest makes. */
    public record SearchStats(long total, List<FacetValue> categories, List<FacetValue> brands) {
    }

    public record CityView(String slug, String name, String district, String country, double latitude, double longitude) {
    }

    public record SavedSearchView(UUID id, String name, String queryString, boolean alertsEnabled, int matchCount,
                                  Instant lastMatchedAt, Instant createdAt) {
    }
}
