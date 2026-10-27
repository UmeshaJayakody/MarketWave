package com.marketwave.search.application;

import com.marketwave.commons.core.error.BadRequestException;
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
import com.marketwave.search.application.port.TextEmbedder;
import com.marketwave.search.domain.City;
import com.marketwave.search.domain.Facets;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.SearchCriteria;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.SortOrder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.HashMap;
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
    static final Duration QUERY_VECTOR_TTL = Duration.ofHours(1);
    /** Semantic results page by offset (their ranking is not a column to keyset on); such cursors start with this. */
    static final String OFFSET_MARK = "@";

    private final CriteriaParser parser;
    private final SearchIndex index;
    private final CityGazetteer gazetteer;
    private final ResultCache cache;
    private final TextEmbedder embedder;
    private final double maxDistance;

    /**
     * @param maxDistance how far (cosine distance) an ad's vector may be from the query's and
     *                    still count as similar; depends on the model (0.45 suits nomic-embed-text,
     *                    where related texts sit below 0.4 and unrelated ones above 0.5)
     */
    public SearchQueries(CriteriaParser parser, SearchIndex index, CityGazetteer gazetteer, ResultCache cache,
                         TextEmbedder embedder,
                         @Value("${marketwave.search.semantic.max-distance:0.45}") double maxDistance) {
        this.parser = parser;
        this.index = index;
        this.gazetteer = gazetteer;
        this.cache = cache;
        this.embedder = embedder;
        this.maxDistance = maxDistance;
    }

    /**
     * Searches with the URL's parameters.
     * <ul>
     *   <li>Keywords match exactly (EXACT), so a search for a model code finds that ad and no
     *       other; if nothing matches, close spellings ("toyta aqua" finds Toyota Aqua: FUZZY);
     *       if still nothing, ads close in meaning, when an embedding model answers (SEMANTIC).</li>
     *   <li>The words left from a typed sentence ({@code smart=1}, like "family") describe rather
     *       than name, so they are ranked by keywords and meaning together (SEMANTIC); without a
     *       model, if they match nothing, the sentence's filters alone are shown (RELAXED).</li>
     * </ul>
     */
    public SearchResult search(Map<String, String> params, String cursor, int limit) {
        SearchCriteria criteria = parser.parse(params);
        SortOrder sort = SortOrder.parse(params.get("sort"), criteria);
        int size = Math.clamp(limit, 1, MAX_LIMIT);
        boolean fuzzy = isFuzzy(params) && criteria.hasText();
        boolean smart = isSmart(params) && criteria.hasText();
        Cursor after = cursor == null || cursor.isBlank() ? null : Cursor.decode(cursor);
        boolean semanticPage = after != null && isOffset(after);

        if (sort == SortOrder.RELEVANCE && criteria.hasText() && !fuzzy && !isRelaxed(params) && (smart || semanticPage)) {
            Optional<SearchResult> semantic = semantic(criteria, after, size);
            if (semantic.isPresent()) {
                return semantic.get();
            }
        }
        if (semanticPage) {
            // A later page of a semantic search, but the model has gone away since: end here.
            return new SearchResult(List.of(), null, sort, MatchMode.SEMANTIC);
        }
        if (isRelaxed(params) && criteria.hasText()) {
            CursorPage<SearchHit> page = index.search(withoutText(criteria), filtersOnly(sort), after, size, false);
            return new SearchResult(page.items(), page.nextCursor(), filtersOnly(sort), MatchMode.RELAXED);
        }

        CursorPage<SearchHit> page = index.search(criteria, sort, after, size, fuzzy);
        if (!fuzzy && page.items().isEmpty() && after == null && criteria.hasText()) {
            CursorPage<SearchHit> similar = index.search(criteria, sort, null, size, true);
            if (!similar.items().isEmpty()) {
                return new SearchResult(similar.items(), similar.nextCursor(), sort, MatchMode.FUZZY);
            }
            if (!smart && sort == SortOrder.RELEVANCE) {
                Optional<SearchResult> byMeaning = semantic(criteria, null, size).filter(result -> !result.items().isEmpty());
                if (byMeaning.isPresent()) {
                    return byMeaning.get();
                }
            }
            if (smart) {
                CursorPage<SearchHit> relaxed = index.search(withoutText(criteria), filtersOnly(sort), null, size, false);
                return new SearchResult(relaxed.items(), relaxed.nextCursor(), filtersOnly(sort), MatchMode.RELAXED);
            }
        }
        return new SearchResult(page.items(), page.nextCursor(), sort, fuzzy ? MatchMode.FUZZY : MatchMode.EXACT);
    }

    /**
     * Counts per filter value. When keywords rank rather than filter (a typed sentence ranked by
     * meaning, a semantic fallback, or a relaxed sentence), the counts are the filters' alone.
     */
    public Facets facets(Map<String, String> params) {
        SearchCriteria criteria = parser.parse(params);
        boolean fuzzy = isFuzzy(params) && criteria.hasText();
        boolean rankedByMeaning = isSmart(params) && criteria.hasText() && !fuzzy && embedder.model().isPresent()
                                  && SortOrder.parse(params.get("sort"), criteria) == SortOrder.RELEVANCE;
        boolean wordsOnlyRank = isRelaxed(params) || "semantic".equalsIgnoreCase(params.get("match"));
        if (criteria.hasText() && (rankedByMeaning || wordsOnlyRank)) {
            SearchCriteria filters = withoutText(criteria);
            String key = "facets:" + CriteriaParser.canonical(withoutKeywords(params), List.of());
            return cache.get(key, Facets.class, FACETS_TTL, () -> index.facets(filters, false));
        }
        String key = "facets:" + CriteriaParser.canonical(params, List.of("match"));
        return cache.get(key, Facets.class, FACETS_TTL, () -> index.facets(criteria, fuzzy));
    }

    /** Hybrid keyword + vector ranking, when there is a model and it answers in time. */
    private Optional<SearchResult> semantic(SearchCriteria criteria, Cursor after, int size) {
        Optional<String> model = embedder.model();
        if (model.isEmpty() || (after != null && !isOffset(after))) {
            return Optional.empty();
        }
        Optional<float[]> vector = queryVector(model.get(), criteria.text());
        if (vector.isEmpty()) {
            return Optional.empty();
        }
        int offset = after == null ? 0 : offset(after);
        SearchIndex.HybridPage page = index.searchHybrid(criteria, vector.get(), model.get(), maxDistance, offset, size);
        String next = page.more() && !page.items().isEmpty()
                ? new Cursor(OFFSET_MARK + (offset + page.items().size()), page.items().getLast().id()).encode()
                : null;
        return Optional.of(new SearchResult(page.items(), next, SortOrder.RELEVANCE, MatchMode.SEMANTIC));
    }

    /** The query's vector, shared across replicas for an hour: the same words are searched again and again. */
    private Optional<float[]> queryVector(String model, String text) {
        String key = "embedding:" + model + ":" + text.strip().toLowerCase(Locale.ROOT);
        return Optional.ofNullable(cache.get(key, float[].class, QUERY_VECTOR_TTL,
                () -> embedder.embedQuery(text).orElse(null)));
    }

    private static boolean isOffset(Cursor cursor) {
        return cursor.sortValue().startsWith(OFFSET_MARK);
    }

    private static int offset(Cursor cursor) {
        try {
            return Math.max(0, Integer.parseInt(cursor.sortValue().substring(OFFSET_MARK.length())));
        } catch (NumberFormatException e) {
            throw new BadRequestException("INVALID_CURSOR", "The pagination cursor is malformed");
        }
    }

    private static SearchCriteria withoutText(SearchCriteria criteria) {
        return criteria.toBuilder().text(null).build();
    }

    private static Map<String, String> withoutKeywords(Map<String, String> params) {
        Map<String, String> copy = new HashMap<>(params);
        copy.remove("q");
        return copy;
    }

    /** Relevance needs keywords; without them, newest first. */
    private static SortOrder filtersOnly(SortOrder sort) {
        return sort == SortOrder.RELEVANCE ? SortOrder.NEWEST : sort;
    }

    private static boolean isSmart(Map<String, String> params) {
        return "1".equals(params.get("smart")) || "true".equalsIgnoreCase(params.get("smart"));
    }

    private static boolean isRelaxed(Map<String, String> params) {
        return "relaxed".equalsIgnoreCase(params.get("match"));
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
