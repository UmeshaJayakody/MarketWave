package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.ComparisonStore;
import com.marketwave.search.domain.compare.Pair;
import com.marketwave.search.domain.compare.WriteUp;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Write-ups in {@code ad_comparisons}. {@link #claim} is one {@code INSERT ... ON CONFLICT DO
 * UPDATE ... WHERE}: Postgres takes the row's lock for the conflicting insert, so of many claims
 * for one pair at the same moment exactly one changes the row (or inserts it), and the rest see
 * it already generating.
 */
@Component
public class JdbcComparisonStore implements ComparisonStore {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public JdbcComparisonStore(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<Stored> find(Pair pair) {
        return jdbc.sql("""
                        SELECT status, content::text AS content, model, prompt_version, a_event_at, b_event_at, started_at,
                               written_at, expires_at
                          FROM ad_comparisons WHERE ad_a = :a AND ad_b = :b
                        """)
                .param("a", pair.first())
                .param("b", pair.second())
                .query((rs, rowNum) -> stored(pair, rs))
                .optional();
    }

    @Override
    public boolean claim(Pair pair, Instant firstEventAt, Instant secondEventAt, int promptVersion, Instant now,
                         Instant stuckBefore, Instant failedBefore) {
        return jdbc.sql("""
                        INSERT INTO ad_comparisons (ad_a, ad_b, status, prompt_version, a_event_at, b_event_at, started_at)
                        VALUES (:a, :b, 'GENERATING', :version, :aEvent, :bEvent, :now)
                        ON CONFLICT (ad_a, ad_b) DO UPDATE
                           SET status = 'GENERATING', prompt_version = EXCLUDED.prompt_version, a_event_at = EXCLUDED.a_event_at,
                               b_event_at = EXCLUDED.b_event_at, started_at = EXCLUDED.started_at, error = NULL
                         WHERE ad_comparisons.status = 'STALE'
                            OR (ad_comparisons.status = 'FAILED' AND ad_comparisons.started_at < :failedBefore)
                            OR (ad_comparisons.status = 'GENERATING' AND ad_comparisons.started_at < :stuckBefore)
                            OR (ad_comparisons.status = 'READY' AND (ad_comparisons.expires_at <= :now
                                OR ad_comparisons.a_event_at < EXCLUDED.a_event_at OR ad_comparisons.b_event_at < EXCLUDED.b_event_at
                                OR ad_comparisons.prompt_version < EXCLUDED.prompt_version))
                        """)
                .param("a", pair.first())
                .param("b", pair.second())
                .param("version", promptVersion)
                .param("aEvent", Timestamp.from(firstEventAt))
                .param("bEvent", Timestamp.from(secondEventAt))
                .param("now", Timestamp.from(now))
                .param("stuckBefore", Timestamp.from(stuckBefore))
                .param("failedBefore", Timestamp.from(failedBefore))
                .update() == 1;
    }

    @Override
    public boolean ready(Pair pair, Instant startedAt, WriteUp content, String model, Instant now, Instant expiresAt) {
        return jdbc.sql("""
                        UPDATE ad_comparisons
                           SET status = 'READY', content = CAST(:content AS jsonb), model = :model, written_at = :now,
                               expires_at = :expires, error = NULL, reports = 0
                         WHERE ad_a = :a AND ad_b = :b AND status = 'GENERATING' AND started_at = :startedAt
                        """)
                .param("content", json.writeValueAsString(content))
                .param("model", model)
                .param("now", Timestamp.from(now))
                .param("expires", Timestamp.from(expiresAt))
                .param("a", pair.first())
                .param("b", pair.second())
                .param("startedAt", Timestamp.from(startedAt))
                .update() == 1;
    }

    @Override
    public void failed(Pair pair, Instant startedAt, String error) {
        jdbc.sql("""
                        UPDATE ad_comparisons SET status = 'FAILED', error = :error
                         WHERE ad_a = :a AND ad_b = :b AND status = 'GENERATING' AND started_at = :startedAt
                        """)
                .param("error", error == null ? null : error.substring(0, Math.min(200, error.length())))
                .param("a", pair.first())
                .param("b", pair.second())
                .param("startedAt", Timestamp.from(startedAt))
                .update();
    }

    @Override
    public void viewed(Pair pair) {
        jdbc.sql("UPDATE ad_comparisons SET views = views + 1 WHERE ad_a = :a AND ad_b = :b")
                .param("a", pair.first())
                .param("b", pair.second())
                .update();
    }

    @Override
    public boolean report(Pair pair, UUID reporterId, String reason, Instant now, int rewriteAt) {
        return jdbc.sql("""
                        WITH added AS (
                            INSERT INTO ad_comparison_reports (ad_a, ad_b, reporter_id, reason, created_at)
                            SELECT ad_a, ad_b, :reporter, :reason, :now FROM ad_comparisons
                             WHERE ad_a = :a AND ad_b = :b AND status = 'READY'
                            ON CONFLICT DO NOTHING
                            RETURNING 1
                        )
                        UPDATE ad_comparisons
                           SET reports = reports + 1, status = CASE WHEN reports + 1 >= :rewriteAt THEN 'STALE' ELSE status END
                         WHERE ad_a = :a AND ad_b = :b AND EXISTS (SELECT 1 FROM added)
                        """)
                .param("reporter", reporterId)
                .param("reason", reason)
                .param("now", Timestamp.from(now))
                .param("a", pair.first())
                .param("b", pair.second())
                .param("rewriteAt", rewriteAt)
                .update() == 1;
    }

    @Override
    public List<Popular> popular(Instant now, int limit) {
        return jdbc.sql("""
                        SELECT c.views, a.slug AS a_slug, a.title AS a_title, a.cover_image_url AS a_image, a.price AS a_price,
                               a.currency AS a_currency, a.manufacture_year AS a_year, b.slug AS b_slug, b.title AS b_title,
                               b.cover_image_url AS b_image, b.price AS b_price, b.currency AS b_currency,
                               b.manufacture_year AS b_year
                          FROM ad_comparisons c
                          JOIN ad_documents a ON a.ad_id = c.ad_a AND a.live
                          JOIN ad_documents b ON b.ad_id = c.ad_b AND b.live
                         WHERE c.status = 'READY' AND c.expires_at > :now
                           AND a.source_event_at <= c.a_event_at AND b.source_event_at <= c.b_event_at
                         ORDER BY c.views DESC, c.written_at DESC
                         LIMIT :limit
                        """)
                .param("now", Timestamp.from(now))
                .param("limit", limit)
                .query((rs, rowNum) -> new Popular(
                        new PopularAd(rs.getString("a_slug"), rs.getString("a_title"), rs.getString("a_image"),
                                rs.getBigDecimal("a_price"), rs.getString("a_currency"), rs.getInt("a_year")),
                        new PopularAd(rs.getString("b_slug"), rs.getString("b_title"), rs.getString("b_image"),
                                rs.getBigDecimal("b_price"), rs.getString("b_currency"), rs.getInt("b_year")),
                        rs.getInt("views")))
                .list();
    }

    private Stored stored(Pair pair, ResultSet rs) throws SQLException {
        String content = rs.getString("content");
        return new Stored(pair, Status.valueOf(rs.getString("status")),
                content == null ? null : json.readValue(content, WriteUp.class), rs.getString("model"), rs.getInt("prompt_version"),
                instant(rs.getTimestamp("a_event_at")), instant(rs.getTimestamp("b_event_at")),
                instant(rs.getTimestamp("started_at")), instant(rs.getTimestamp("written_at")),
                instant(rs.getTimestamp("expires_at")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
