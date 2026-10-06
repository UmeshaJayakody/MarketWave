package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.SavedSearchMatcher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Matches one new ad against every saved search in a single statement: each criterion is a
 * column that is either null (any) or must agree with the ad. Inserting into
 * saved_search_matches with ON CONFLICT DO NOTHING makes it idempotent: a replayed or
 * re-published ad returns no match the second time, so nobody is alerted twice.
 */
@Repository
public class JdbcSavedSearchMatcher implements SavedSearchMatcher {

    private static final String MATCH = """
            WITH matched AS (
                INSERT INTO saved_search_matches (saved_search_id, ad_id, matched_at)
                SELECT s.id, d.ad_id, :now
                FROM saved_searches s
                JOIN ad_documents d ON d.ad_id = :adId AND d.live
                WHERE s.alerts_enabled
                  AND s.user_id IS DISTINCT FROM d.owner_id
                  AND (s.q IS NULL OR d.search_vector @@ websearch_to_tsquery('english', unaccent(s.q)))
                  AND (s.country IS NULL OR s.country = d.country)
                  AND (s.category_slug IS NULL OR s.category_slug = d.category_slug)
                  AND (s.brand_slug IS NULL OR s.brand_slug = d.brand_slug)
                  AND (s.model_slug IS NULL OR s.model_slug = d.model_slug)
                  AND (s.body_type_slug IS NULL OR s.body_type_slug = d.body_type_slug)
                  AND (s.fuel_type IS NULL OR s.fuel_type = d.fuel_type)
                  AND (s.transmission IS NULL OR s.transmission = d.transmission)
                  AND (s.condition IS NULL OR s.condition = d.condition)
                  AND (s.availability IS NULL OR s.availability = d.availability)
                  AND (s.year_min IS NULL OR d.manufacture_year >= s.year_min)
                  AND (s.year_max IS NULL OR d.manufacture_year <= s.year_max)
                  AND (s.price_min IS NULL OR d.price >= s.price_min)
                  AND (s.price_max IS NULL OR d.price <= s.price_max)
                  AND (s.mileage_max IS NULL OR coalesce(d.mileage_km, 0) <= s.mileage_max)
                  AND (s.city IS NULL OR lower(s.city) = lower(d.city))
                  AND (s.latitude IS NULL OR ST_DWithin(d.location,
                           ST_SetSRID(ST_MakePoint(s.longitude, s.latitude), 4326)::geography, s.radius_km * 1000))
                ON CONFLICT DO NOTHING
                RETURNING saved_search_id
            )
            UPDATE saved_searches s
            SET match_count = s.match_count + 1, last_matched_at = :now
            FROM matched m
            WHERE s.id = m.saved_search_id
            RETURNING s.id, s.user_id, s.name, s.query_string
            """;

    private final JdbcClient jdbc;

    public JdbcSavedSearchMatcher(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Match> recordMatches(UUID adId, Instant now) {
        return jdbc.sql(MATCH)
                .param("adId", adId)
                .param("now", Timestamp.from(now))
                .query((rs, rowNum) -> new Match(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getString("name"), rs.getString("query_string")))
                .list();
    }
}
