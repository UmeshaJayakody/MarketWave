package com.marketwave.search.application;

import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.search.application.SearchViews.CityView;
import com.marketwave.search.application.SearchViews.MatchMode;
import com.marketwave.search.application.SearchViews.SearchResult;
import com.marketwave.search.application.SearchViews.SearchStats;
import com.marketwave.search.application.SearchViews.Suggestions;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.application.port.ResultCache;
import com.marketwave.search.application.port.SearchIndex;
import com.marketwave.search.domain.City;
import com.marketwave.search.domain.Facets;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.SearchCriteria;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.SortOrder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class SearchQueries {

    public static final int DEFAULT_LIMIT = 24;
    public static final int MAX_LIMIT = 60;

    /** Shared, computed results go stale this quickly at most; new ads show in counts within a minute. */
    static final Duration FACETS_TTL = Duration.ofSeconds(60);
    static final Duration SUGGESTIONS_TTL = Duration.ofMinutes(5);
    static final Duration STATS_TTL = Duration.ofMinutes(5);

    private final CriteriaParser parser;
    private final SearchIndex index;
    private final CityGazetteer gazetteer;
    private final ResultCache cache;

    public SearchQueries(CriteriaParser parser, SearchIndex index, CityGazetteer gazetteer, ResultCache cache) {
        this.parser = parser;
        this.index = index;
        this.gazetteer = gazetteer;
        this.cache = cache;
    }

    /**
     * Searches with the URL's parameters. When keywords match nothing exactly on the first
     * page, searches again by spelling similarity ("toyta aqua" finds Toyota Aqua) and says so.
     */
    public SearchResult search(Map<String, String> params, String cursor, int limit) {
        SearchCriteria criteria = parser.parse(params);
        SortOrder sort = SortOrder.parse(params.get("sort"), criteria);
        Cursor after = cursor == null || cursor.isBlank() ? null : Cursor.decode(cursor);
        int size = Math.clamp(limit, 1, MAX_LIMIT);
        boolean fuzzy = isFuzzy(params) && criteria.hasText();

        CursorPage<SearchHit> page = index.search(criteria, sort, after, size, fuzzy);
        if (!fuzzy && page.items().isEmpty() && after == null && criteria.hasText()) {
            CursorPage<SearchHit> similar = index.search(criteria, sort, null, size, true);
            if (!similar.items().isEmpty()) {
                return new SearchResult(similar.items(), similar.nextCursor(), sort, MatchMode.FUZZY);
            }
        }
        return new SearchResult(page.items(), page.nextCursor(), sort, fuzzy ? MatchMode.FUZZY : MatchMode.EXACT);
    }

    public Facets facets(Map<String, String> params) {
        SearchCriteria criteria = parser.parse(params);
        boolean fuzzy = isFuzzy(params) && criteria.hasText();
        String key = "facets:" + CriteriaParser.canonical(params, List.of("match"));
        return cache.get(key, Facets.class, FACETS_TTL, () -> index.facets(criteria, fuzzy));
    }

    public Suggestions suggest(String input, String country) {
        String text = input == null ? "" : input.strip();
        if (text.length() < 2) {
            return new Suggestions(List.of());
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        String key = "suggest:" + (country == null ? "*" : country) + ":" + normalized;
        return cache.get(key, Suggestions.class, SUGGESTIONS_TTL,
                () -> new Suggestions(index.suggest(normalized, country, 8)));
    }

    public SearchStats stats(String country) {
        return cache.get("stats:" + (country == null ? "*" : country), SearchStats.class, STATS_TTL,
                () -> index.stats(country));
    }

    public List<CityView> cities(String input, String country) {
        String text = input == null ? "" : input.strip();
        return gazetteer.search(text, country == null ? CriteriaParser.DEFAULT_COUNTRY : country, 10).stream()
                .map(SearchQueries::view).toList();
    }

    public Optional<CityView> nearestCity(double latitude, double longitude) {
        return gazetteer.nearest(new GeoPoint(latitude, longitude)).map(SearchQueries::view);
    }

    private static boolean isFuzzy(Map<String, String> params) {
        return "fuzzy".equalsIgnoreCase(params.get("match"));
    }

    private static CityView view(City city) {
        return new CityView(city.slug(), city.name(), city.district(), city.country(),
                city.location().latitude(), city.location().longitude());
    }
}
