package com.marketwave.search.application;

import com.marketwave.search.domain.Facets.FacetValue;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.SortOrder;
import com.marketwave.search.domain.query.QueryInterpretation;
import com.marketwave.search.domain.query.QueryInterpretation.Understood;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Response shapes of the search API. */
public final class SearchViews {

    private SearchViews() {
    }

    public enum MatchMode {
        /** Full-text match on the keywords. */
        EXACT,
        /** Nothing matched exactly; results are close spellings (typo tolerance). Pass match=fuzzy for further pages. */
        FUZZY,
        /**
         * Ranked by meaning: a typed sentence's words with keywords and meaning together, or,
         * when nothing matched the words or their spelling, the ads closest in meaning. Pass
         * match=semantic to count facets the same way.
         */
        SEMANTIC,
        /** A typed sentence's leftover words matched nothing, so these are its filters alone. Pass match=relaxed for further pages. */
        RELAXED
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

    /**
     * A sentence read as filters.
     *
     * @param queryString the /vehicles URL parameters that apply it
     */
    public record UnderstandView(Map<String, String> filters, List<Understood> understood, String keywords,
                                 QueryInterpretation.Source source, String queryString) {
    }

    public record CityView(String slug, String name, String district, String country, double latitude, double longitude) {
    }

    public record SavedSearchView(UUID id, String name, String queryString, boolean alertsEnabled, int matchCount,
                                  Instant lastMatchedAt, Instant createdAt) {
    }
}
