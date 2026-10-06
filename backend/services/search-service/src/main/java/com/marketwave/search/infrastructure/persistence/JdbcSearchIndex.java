package com.marketwave.search.infrastructure.persistence;

import com.marketwave.commons.core.paging.Cursor;
import com.marketwave.commons.core.paging.CursorPage;
import com.marketwave.search.application.SearchViews.SearchStats;
import com.marketwave.search.application.SearchViews.Suggestion;
import com.marketwave.search.application.port.SearchIndex;
import com.marketwave.search.domain.AdDocument;
import com.marketwave.search.domain.Facet;
import com.marketwave.search.domain.Facets;
import com.marketwave.search.domain.Facets.FacetValue;
import com.marketwave.search.domain.SearchCriteria;
import com.marketwave.search.domain.SearchHit;
import com.marketwave.search.domain.SortOrder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Queries over the read model. Full-text search uses the weighted tsvector (GIN index),
 * radius search the geography column (GiST index), and every sort order paginates by
 * keyset on (sort value, ad id), so deep pages cost the same as the first.
 */
@Repository
public class JdbcSearchIndex implements SearchIndex {

    private static final String HIT_COLUMNS = """
            d.ad_id, d.slug, d.title, d.price, d.currency, d.negotiable, d.brand_name, d.model_name,
            d.manufacture_year, d.mileage_km, d.fuel_type, d.transmission, d.condition, d.city, d.country,
            ST_Y(d.location::geometry) AS latitude, ST_X(d.location::geometry) AS longitude,
            d.cover_image_url, d.photo_count, d.store_id, d.published_at,
            d.availability, d.expected_arrival, d.origin_country,
            (SELECT c.places FROM preorder_capacity c WHERE c.ad_id = d.ad_id) AS preorder_places,
            (SELECT c.registered FROM preorder_capacity c WHERE c.ad_id = d.ad_id) AS preorder_registered,
            (SELECT c.open FROM preorder_capacity c WHERE c.ad_id = d.ad_id) AS preorder_open""";

    private static final int FACET_LIMIT = 60;
    /** How many keyword and how many vector candidates go into the fusion. */
    static final int CANDIDATES = 100;
    /** Reciprocal rank fusion's constant: a document's score is the sum of 1 / (K + its rank) in each list. */
    static final int RRF_K = 60;

    private final JdbcClient jdbc;
    private final TransactionTemplate readOnly;

    public JdbcSearchIndex(JdbcClient jdbc, PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
    }

    /** How one sort order maps to SQL: the key expression, its direction and its type (to cast cursor values back). */
    private record SortSpec(String key, boolean descending, String type) {

        static SortSpec of(SortOrder sort, boolean fuzzy) {
            return switch (sort) {
                // Rounded so the value in the cursor compares exactly equal on the next page.
                case RELEVANCE -> new SortSpec(fuzzy
                        ? "round(greatest(word_similarity(:text, d.title), word_similarity(:text, "
                          + SqlFilter.MAKE_MODEL + "))::numeric, 6)"
                        : "round(ts_rank_cd(d.search_vector, " + SqlFilter.TS_QUERY + ", 32)::numeric, 6)",
                        true, "numeric");
                case NEWEST -> new SortSpec("d.published_at", true, "timestamptz");
                case PRICE_LOW -> new SortSpec("d.price", false, "numeric");
                case PRICE_HIGH -> new SortSpec("d.price", true, "numeric");
                case YEAR_NEWEST -> new SortSpec("d.manufacture_year", true, "integer");
                case MILEAGE_LOW -> new SortSpec("coalesce(d.mileage_km, 0)", false, "integer");
                case NEAREST -> new SortSpec("round((ST_Distance(d.location, " + SqlFilter.POINT + ") / 1000)::numeric, 3)",
                        false, "numeric");
            };
        }
    }

    private record Row(SearchHit hit, String sortKey) {
    }

    @Override
    public CursorPage<SearchHit> search(SearchCriteria criteria, SortOrder sort, Cursor after, int limit, boolean fuzzy) {
        SqlFilter filter = SqlFilter.of(criteria, fuzzy);
        SortSpec spec = SortSpec.of(sort, fuzzy);
        Map<String, Object> params = new HashMap<>(filter.params());
        if (criteria.hasLocation()) {
            params.putAll(SqlFilter.pointParams(criteria));
        }
        String direction = spec.descending() ? "DESC" : "ASC";
        if (after != null) {
            filter.and("(" + spec.key() + ", d.ad_id) " + (spec.descending() ? "<" : ">")
                    + " (CAST(:cursorKey AS " + spec.type() + "), :cursorId)");
            params.put("cursorKey", after.sortValue());
            params.put("cursorId", after.id());
        }
        params.put("limit", limit + 1);
        String distance = criteria.hasLocation()
                ? "round((ST_Distance(d.location, " + SqlFilter.POINT + ") / 1000)::numeric, 1)"
                : "NULL::numeric";

        List<Row> rows = jdbc.sql("SELECT " + HIT_COLUMNS + ", " + distance + " AS distance_km, "
                        + spec.key() + " AS sort_key FROM ad_documents d WHERE " + filter.sql()
                        + " ORDER BY sort_key " + direction + ", d.ad_id " + direction + " LIMIT :limit")
                .params(params)
                .query((rs, rowNum) -> new Row(hit(rs), rs.getString("sort_key")))
                .list();
        return CursorPage.of(rows, limit, row -> new Cursor(row.sortKey(), row.hit().id())).map(Row::hit);
    }

    /**
     * Two candidate lists under the same filters, fused: the best full-text matches (GIN) and
     * the nearest vectors (HNSW). Reciprocal rank fusion needs no score calibration between
     * the two (ts_rank and cosine distance are not comparable), and an ad that is in both
     * lists rises to the top.
     */
    @Override
    public HybridPage searchHybrid(SearchCriteria criteria, float[] vector, String model, double maxDistance, int offset,
                                   int limit) {
        SqlFilter keyword = SqlFilter.of(criteria, false);
        SqlFilter nearest = SqlFilter.of(criteria.toBuilder().text(null).build(), false)
                .and("d.embedding IS NOT NULL")
                .and("d.embedding_model = :model");
        Map<String, Object> params = new HashMap<>(keyword.params());
        params.putAll(nearest.params());
        if (criteria.hasLocation()) {
            params.putAll(SqlFilter.pointParams(criteria));
        }
        params.put("vector", Vectors.literal(vector));
        params.put("model", model);
        params.put("candidates", CANDIDATES);
        params.put("maxDistance", maxDistance);
        params.put("limit", limit + 1);
        params.put("offset", offset);
        String distance = criteria.hasLocation()
                ? "round((ST_Distance(d.location, " + SqlFilter.POINT + ") / 1000)::numeric, 1)"
                : "NULL::numeric";
        String sql = """
                WITH keyword AS (
                    SELECT d.ad_id, row_number() OVER (ORDER BY ts_rank_cd(d.search_vector, %1$s, 32) DESC, d.ad_id) AS rank
                    FROM ad_documents d WHERE %2$s
                    ORDER BY rank LIMIT :candidates
                ), semantic AS (
                    SELECT ad_id, row_number() OVER (ORDER BY distance, ad_id) AS rank FROM (
                        SELECT d.ad_id, d.embedding <=> CAST(:vector AS vector) AS distance
                        FROM ad_documents d WHERE %3$s
                        ORDER BY distance LIMIT :candidates
                    ) closest
                    -- Nearest is not the same as near: past this distance an ad is about something else.
                    WHERE distance < :maxDistance
                ), fused AS (
                    SELECT ad_id, sum(1.0 / (%4$d + rank)) AS score
                    FROM (SELECT ad_id, rank FROM keyword UNION ALL SELECT ad_id, rank FROM semantic) ranked
                    GROUP BY ad_id
                )
                SELECT %5$s, %6$s AS distance_km
                FROM fused f JOIN ad_documents d ON d.ad_id = f.ad_id
                ORDER BY f.score DESC, d.ad_id
                LIMIT :limit OFFSET :offset
                """.formatted(SqlFilter.TS_QUERY, keyword.sql(), nearest.sql(), RRF_K, HIT_COLUMNS, distance);

        List<SearchHit> rows = readOnly.execute(status -> {
            // Filters are applied while walking the HNSW graph: keep walking until enough rows
            // pass them (pgvector 0.8 iterative scans), instead of returning fewer than asked.
            jdbc.sql("SET LOCAL hnsw.ef_search = " + CANDIDATES).update();
            jdbc.sql("SET LOCAL hnsw.iterative_scan = relaxed_order").update();
            return jdbc.sql(sql).params(params).query((rs, rowNum) -> hit(rs)).list();
        });
        boolean more = rows.size() > limit;
        return new HybridPage(more ? rows.subList(0, limit) : rows, more);
    }

    @Override
    public Facets facets(SearchCriteria criteria, boolean fuzzy) {
        Map<String, Object> params = new HashMap<>();
        List<String> parts = new ArrayList<>();

        SqlFilter all = SqlFilter.of(criteria, fuzzy);
        params.putAll(all.params());
        parts.add("SELECT 'TOTAL' AS facet, NULL::text AS value, NULL::text AS label, count(*) AS n "
                + "FROM ad_documents d WHERE " + all.sql());

        facetPart(parts, params, criteria, fuzzy, Facet.CATEGORY, "d.category_slug", "d.category_name");
        facetPart(parts, params, criteria, fuzzy, Facet.BRAND, "d.brand_slug", "d.brand_name");
        if (criteria.brand() != null) {
            facetPart(parts, params, criteria, fuzzy, Facet.MODEL, "d.model_slug", "d.model_name");
        }
        facetPart(parts, params, criteria, fuzzy, Facet.BODY_TYPE, "d.body_type_slug", "d.body_type_name");
        facetPart(parts, params, criteria, fuzzy, Facet.FUEL_TYPE, "d.fuel_type", "NULL::text");
        facetPart(parts, params, criteria, fuzzy, Facet.TRANSMISSION, "d.transmission", "NULL::text");
        facetPart(parts, params, criteria, fuzzy, Facet.CONDITION, "d.condition", "NULL::text");

        Map<String, List<FacetValue>> byFacet = new HashMap<>();
        long[] total = {0};
        // One round trip for the total and every facet.
        jdbc.sql(String.join("\nUNION ALL\n", parts)).params(params).query(rs -> {
            String facet = rs.getString("facet");
            if ("TOTAL".equals(facet)) {
                total[0] = rs.getLong("n");
            } else {
                byFacet.computeIfAbsent(facet, key -> new ArrayList<>())
                        .add(new FacetValue(rs.getString("value"), rs.getString("label"), rs.getLong("n")));
            }
        });
        return new Facets(total[0], values(byFacet, Facet.CATEGORY), values(byFacet, Facet.BRAND),
                values(byFacet, Facet.MODEL), values(byFacet, Facet.BODY_TYPE), values(byFacet, Facet.FUEL_TYPE),
                values(byFacet, Facet.TRANSMISSION), values(byFacet, Facet.CONDITION));
    }

    /** One facet, counted without its own filter (disjunctive faceting). */
    private static void facetPart(List<String> parts, Map<String, Object> params, SearchCriteria criteria,
                                  boolean fuzzy, Facet facet, String valueColumn, String labelColumn) {
        SqlFilter filter = SqlFilter.of(criteria.without(facet), fuzzy);
        params.putAll(filter.params());
        parts.add("(SELECT '" + facet.name() + "' AS facet, " + valueColumn + " AS value, " + labelColumn
                + " AS label, count(*) AS n FROM ad_documents d WHERE " + filter.sql() + " AND " + valueColumn
                + " IS NOT NULL GROUP BY 2, 3 ORDER BY n DESC, value LIMIT " + FACET_LIMIT + ")");
    }

    private static List<FacetValue> values(Map<String, List<FacetValue>> byFacet, Facet facet) {
        return List.copyOf(byFacet.getOrDefault(facet.name(), List.of()));
    }

    @Override
    public List<Suggestion> suggest(String input, String country, int limit) {
        SqlFilter live = SqlFilter.live().equal("d.country", "country", country);
        Map<String, Object> params = new HashMap<>(live.params());
        params.put("input", input);
        params.put("prefix", escapeLike(input) + "%");
        params.put("limit", limit);
        String makeModel = "lower" + SqlFilter.MAKE_MODEL;
        return jdbc.sql("""
                        SELECT label, brand, model, n FROM (
                            SELECT d.brand_name AS label, d.brand_slug AS brand, NULL::text AS model, count(*) AS n,
                                   0 AS kind, TRUE AS prefix
                            FROM ad_documents d
                            WHERE %1$s AND lower(d.brand_name) LIKE :prefix ESCAPE '\\'
                            GROUP BY d.brand_name, d.brand_slug
                            UNION ALL
                            SELECT d.brand_name || ' ' || d.model_name, d.brand_slug, d.model_slug, count(*), 1,
                                   bool_or(%2$s LIKE :prefix ESCAPE '\\' OR lower(d.model_name) LIKE :prefix ESCAPE '\\')
                            FROM ad_documents d
                            WHERE %1$s AND (%2$s LIKE :prefix ESCAPE '\\' OR lower(d.model_name) LIKE :prefix ESCAPE '\\'
                                            OR word_similarity(:input, %3$s) >= 0.5)
                            GROUP BY d.brand_name, d.model_name, d.brand_slug, d.model_slug
                        ) s
                        ORDER BY prefix DESC, kind, n DESC, label
                        LIMIT :limit
                        """.formatted(live.sql(), makeModel, SqlFilter.MAKE_MODEL))
                .params(params)
                .query((rs, rowNum) -> new Suggestion(rs.getString("label"), rs.getString("brand"),
                        rs.getString("model"), rs.getLong("n")))
                .list();
    }

    @Override
    public SearchStats stats(String country) {
        SqlFilter live = SqlFilter.live().equal("d.country", "country", country);
        List<FacetValue> categories = new ArrayList<>();
        List<FacetValue> brands = new ArrayList<>();
        long[] total = {0};
        jdbc.sql("""
                        SELECT 'TOTAL' AS facet, NULL::text AS value, NULL::text AS label, count(*) AS n
                        FROM ad_documents d WHERE %1$s
                        UNION ALL
                        (SELECT 'CATEGORY', d.category_slug, d.category_name, count(*) AS n FROM ad_documents d
                         WHERE %1$s GROUP BY 2, 3 ORDER BY n DESC)
                        UNION ALL
                        (SELECT 'BRAND', d.brand_slug, d.brand_name, count(*) AS n FROM ad_documents d
                         WHERE %1$s GROUP BY 2, 3 ORDER BY n DESC, 3 LIMIT 12)
                        """.formatted(live.sql()))
                .params(live.params())
                .query(rs -> {
                    FacetValue value = new FacetValue(rs.getString("value"), rs.getString("label"), rs.getLong("n"));
                    switch (rs.getString("facet")) {
                        case "TOTAL" -> total[0] = value.count();
                        case "CATEGORY" -> categories.add(value);
                        default -> brands.add(value);
                    }
                });
        return new SearchStats(total[0], categories, brands);
    }

    private static SearchHit hit(ResultSet rs) throws SQLException {
        Timestamp published = rs.getTimestamp("published_at");
        return new SearchHit(
                rs.getObject("ad_id", UUID.class), rs.getString("slug"), rs.getString("title"),
                rs.getBigDecimal("price"), rs.getString("currency"), rs.getBoolean("negotiable"),
                rs.getString("brand_name"), rs.getString("model_name"), rs.getInt("manufacture_year"),
                rs.getObject("mileage_km", Integer.class), rs.getString("fuel_type"), rs.getString("transmission"),
                rs.getString("condition"), rs.getString("city"), rs.getString("country"),
                rs.getObject("latitude", Double.class), rs.getObject("longitude", Double.class),
                rs.getString("cover_image_url"), rs.getInt("photo_count"), rs.getObject("store_id", UUID.class),
                published == null ? null : published.toInstant(), rs.getObject("distance_km", BigDecimal.class),
                rs.getString("availability"), preOrder(rs));
    }

    private static SearchHit.PreOrder preOrder(ResultSet rs) throws SQLException {
        if (!AdDocument.PRE_ORDER.equals(rs.getString("availability"))) {
            return null;
        }
        java.sql.Date arrival = rs.getDate("expected_arrival");
        return new SearchHit.PreOrder(arrival == null ? null : YearMonth.from(arrival.toLocalDate()).toString(),
                rs.getString("origin_country"), rs.getObject("preorder_places", Integer.class),
                rs.getObject("preorder_registered", Integer.class), rs.getObject("preorder_open", Boolean.class));
    }

    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
