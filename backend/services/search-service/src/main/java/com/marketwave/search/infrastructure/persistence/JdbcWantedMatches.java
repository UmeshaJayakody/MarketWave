package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.WantedMatches;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Wanted-request matching, the same reverse search as saved searches: one new ad against
 * every open request in one statement, recorded with ON CONFLICT DO NOTHING so a replayed or
 * re-published ad never notifies the same buyer twice.
 */
@Repository
public class JdbcWantedMatches implements WantedMatches {

    private static final String AUTOMATIC = """
            WITH matched AS (
                INSERT INTO wanted_matches (request_id, ad_id, source, matched_at)
                SELECT w.id, d.ad_id, 'AUTO', :now
                FROM wanted_requests w
                JOIN ad_documents d ON d.ad_id = :adId AND d.live
                WHERE w.status = 'OPEN' AND w.expires_at > :now
                  AND w.user_id IS DISTINCT FROM d.owner_id
                  AND w.country = d.country
                  AND (w.category_slug IS NULL OR w.category_slug = d.category_slug)
                  AND (w.brand_slug IS NULL OR w.brand_slug = d.brand_slug)
                  AND (w.model_slug IS NULL OR w.model_slug = d.model_slug)
                  AND (w.body_type_slug IS NULL OR w.body_type_slug = d.body_type_slug)
                  AND (w.fuel_type IS NULL OR w.fuel_type = d.fuel_type)
                  AND (w.transmission IS NULL OR w.transmission = d.transmission)
                  AND (w.condition IS NULL OR w.condition = d.condition)
                  AND (w.year_min IS NULL OR d.manufacture_year >= w.year_min)
                  AND (w.year_max IS NULL OR d.manufacture_year <= w.year_max)
                  AND (w.price_min IS NULL OR d.price >= w.price_min)
                  AND (w.price_max IS NULL OR d.price <= w.price_max)
                  AND (w.mileage_max IS NULL OR coalesce(d.mileage_km, 0) <= w.mileage_max)
                  AND (w.latitude IS NULL OR ST_DWithin(d.location,
                           ST_SetSRID(ST_MakePoint(w.longitude, w.latitude), 4326)::geography, w.radius_km * 1000))
                ON CONFLICT DO NOTHING
                RETURNING request_id
            )
            UPDATE wanted_requests w
            SET match_count = w.match_count + 1, last_matched_at = :now
            FROM matched m
            WHERE w.id = m.request_id
            RETURNING w.id, w.user_id, w.title
            """;

    private static final String AD_COLUMNS = "d.ad_id, d.slug, d.title, d.price, d.currency, d.city, d.cover_image_url";

    private final JdbcClient jdbc;

    public JdbcWantedMatches(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Match> recordAutomatic(UUID adId, Instant now) {
        return jdbc.sql(AUTOMATIC)
                .param("adId", adId)
                .param("now", Timestamp.from(now))
                .query((rs, rowNum) -> new Match(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getString("title")))
                .list();
    }

    @Override
    public Optional<Ad> liveAdOf(UUID adId, UUID sellerId) {
        return jdbc.sql("SELECT " + AD_COLUMNS + " FROM ad_documents d WHERE d.ad_id = :adId AND d.live AND d.owner_id = :sellerId")
                .param("adId", adId)
                .param("sellerId", sellerId)
                .query((rs, rowNum) -> ad(rs))
                .optional();
    }

    @Override
    public boolean recordOffer(UUID requestId, UUID adId, UUID sellerId, String message, Instant now) {
        int inserted = jdbc.sql("""
                        INSERT INTO wanted_matches (request_id, ad_id, source, offered_by, message, matched_at)
                        VALUES (:requestId, :adId, 'OFFERED', :sellerId, :message, :now)
                        ON CONFLICT DO NOTHING
                        """)
                .param("requestId", requestId)
                .param("adId", adId)
                .param("sellerId", sellerId)
                .param("message", message)
                .param("now", Timestamp.from(now))
                .update();
        if (inserted == 1) {
            jdbc.sql("UPDATE wanted_requests SET match_count = match_count + 1, last_matched_at = :now WHERE id = :id")
                    .param("now", Timestamp.from(now))
                    .param("id", requestId)
                    .update();
        }
        return inserted == 1;
    }

    @Override
    public int offersBy(UUID requestId, UUID sellerId) {
        return jdbc.sql("SELECT count(*) FROM wanted_matches WHERE request_id = :requestId AND offered_by = :sellerId")
                .param("requestId", requestId)
                .param("sellerId", sellerId)
                .query(Integer.class)
                .single();
    }

    @Override
    public List<MatchedAd> matchesOf(UUID requestId) {
        return jdbc.sql("""
                        SELECT %s, d.live AND (d.expires_at IS NULL OR d.expires_at > now()) AS live,
                               m.source, m.message, m.matched_at
                        FROM wanted_matches m JOIN ad_documents d ON d.ad_id = m.ad_id
                        WHERE m.request_id = :requestId AND d.slug IS NOT NULL
                        ORDER BY m.matched_at DESC, m.ad_id
                        LIMIT 100
                        """.formatted(AD_COLUMNS))
                .param("requestId", requestId)
                .query((rs, rowNum) -> new MatchedAd(ad(rs), rs.getBoolean("live"), "OFFERED".equals(rs.getString("source")),
                        rs.getString("message"), rs.getTimestamp("matched_at").toInstant()))
                .list();
    }

    private static Ad ad(ResultSet rs) throws SQLException {
        return new Ad(rs.getObject("ad_id", UUID.class), rs.getString("slug"), rs.getString("title"),
                rs.getBigDecimal("price"), rs.getString("currency"), rs.getString("city"), rs.getString("cover_image_url"));
    }
}
