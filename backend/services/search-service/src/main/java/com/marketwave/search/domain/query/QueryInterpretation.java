package com.marketwave.search.domain.query;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a typed sentence asks for, as /vehicles filters plus the words left over. For
 * "family SUV under 8 million near Kandy": body=suv, priceMax=8000000, near=kandy,
 * radiusKm=25, and the keyword "family" (left for ranking).
 *
 * @param filters    URL parameters for /vehicles, in the order they were understood
 * @param understood each recognised phrase and the filters it set, to show and undo
 * @param keywords   the rest of the sentence, or null
 * @param source     who understood it: the rules alone, or a language model as well
 */
public record QueryInterpretation(Map<String, String> filters, List<Understood> understood, String keywords, Source source) {

    public enum Source { RULES, AI }

    /** "under 8 million" was read as priceMax=8000000, shown as "Under 8 million". */
    public record Understood(String phrase, String label, List<String> keys) {
    }

    public QueryInterpretation {
        filters = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(filters));
        understood = List.copyOf(understood);
        keywords = keywords == null || keywords.isBlank() ? null : keywords.strip();
    }

    public boolean understoodAnything() {
        return !filters.isEmpty();
    }
}
