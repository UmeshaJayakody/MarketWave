package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.domain.SearchCriteria;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the WHERE clause for a search from its criteria. Values only ever travel as bind
 * parameters; the SQL text is assembled from fixed fragments, so criteria cannot inject SQL.
 * Parameter names are the same for the same criterion everywhere, which lets several
 * filters (one per facet) share one parameter map in a single UNION query.
 */
final class SqlFilter {

    /** The query point for radius filters and distance sorting. */
    static final String POINT = "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography";
    static final String TS_QUERY = "websearch_to_tsquery('english', unaccent(:text))";
    static final String MAKE_MODEL = "(d.brand_name || ' ' || d.model_name)";
    /** Trigram similarity on title or make and model: survives typos that full-text search cannot. */
    static final double FUZZY_THRESHOLD = 0.45;

    private final List<String> clauses = new ArrayList<>();
    private final Map<String, Object> params = new HashMap<>();

    private SqlFilter() {
    }

    /** Live, unexpired rows only. */
    static SqlFilter live() {
        SqlFilter filter = new SqlFilter();
        filter.clauses.add("d.live");
        // Belt and braces: listing-service also unpublishes expired ads, but events can lag.
        filter.clauses.add("(d.expires_at IS NULL OR d.expires_at > now())");
        return filter;
    }

    static SqlFilter of(SearchCriteria criteria, boolean fuzzy) {
        SqlFilter filter = live();
        if (criteria.hasText()) {
            filter.params.put("text", criteria.text());
            filter.clauses.add(fuzzy
                    ? "(word_similarity(:text, d.title) >= " + FUZZY_THRESHOLD
                      + " OR word_similarity(:text, " + MAKE_MODEL + ") >= " + FUZZY_THRESHOLD + ")"
                    : "d.search_vector @@ " + TS_QUERY);
        }
        filter.equal("d.country", "country", criteria.country())
                .equal("d.category_slug", "category", criteria.category())
                .equal("d.brand_slug", "brand", criteria.brand())
                .equal("d.model_slug", "model", criteria.model())
                .equal("d.body_type_slug", "bodyType", criteria.bodyType())
                .equal("d.fuel_type", "fuelType", criteria.fuelType())
                .equal("d.transmission", "transmission", criteria.transmission())
                .equal("d.condition", "condition", criteria.condition())
                .equal("d.store_id", "storeId", criteria.storeId())
                .equal("d.availability", "availability", criteria.availability())
                .compare("d.manufacture_year", ">=", "yearMin", criteria.yearMin())
                .compare("d.manufacture_year", "<=", "yearMax", criteria.yearMax())
                .compare("d.price", ">=", "priceMin", criteria.priceMin())
                .compare("d.price", "<=", "priceMax", criteria.priceMax())
                // Brand-new vehicles often have no mileage recorded: treat as zero.
                .compare("coalesce(d.mileage_km, 0)", "<=", "mileageMax", criteria.mileageMax());
        if (criteria.city() != null) {
            filter.clauses.add("lower(d.city) = lower(:city)");
            filter.params.put("city", criteria.city());
        }
        if (criteria.hasLocation()) {
            filter.clauses.add("ST_DWithin(d.location, " + POINT + ", :radiusMeters)");
            filter.params.putAll(pointParams(criteria));
            filter.params.put("radiusMeters", criteria.radiusKm() * 1000.0);
        }
        return filter;
    }

    static Map<String, Object> pointParams(SearchCriteria criteria) {
        return Map.of("lat", criteria.near().latitude(), "lng", criteria.near().longitude());
    }

    SqlFilter equal(String column, String param, Object value) {
        return compare(column, "=", param, value);
    }

    SqlFilter compare(String column, String operator, String param, Object value) {
        if (value != null) {
            clauses.add(column + " " + operator + " :" + param);
            params.put(param, value);
        }
        return this;
    }

    SqlFilter and(String clause) {
        clauses.add(clause);
        return this;
    }

    String sql() {
        return String.join(" AND ", clauses);
    }

    Map<String, Object> params() {
        return params;
    }
}
