package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.PriceHistoryStore;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Price periods in {@code price_observations}. Writes only ever follow a read-model write that
 * won (newer event time), so per ad they arrive in order and a period never runs backwards.
 */
@Repository
public class JdbcPriceHistoryStore implements PriceHistoryStore {

    /** Untyped nulls cannot be compared in Postgres; the casts give the optional columns a type. */
    private static final String SAME_SPEC = """
            country = :country AND brand_slug = :brand AND model_slug = :model AND manufacture_year = :year
            AND fuel_type IS NOT DISTINCT FROM CAST(:fuelType AS VARCHAR)
            AND transmission IS NOT DISTINCT FROM CAST(:transmission AS VARCHAR)
            """;

    private final JdbcClient jdbc;

    public JdbcPriceHistoryStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void live(Observation observation, Instant at) {
        Map<String, Object> params = new HashMap<>();
        params.put("adId", observation.adId());
        params.put("country", observation.country());
        params.put("brand", observation.brand());
        params.put("model", observation.model());
        params.put("year", observation.year());
        params.put("fuelType", observation.fuelType());
        params.put("transmission", observation.transmission());
        params.put("price", observation.price());
        params.put("currency", observation.currency());
        params.put("at", Timestamp.from(at));
        jdbc.sql("""
                        UPDATE price_observations SET live_to = :at
                        WHERE ad_id = :adId AND live_to IS NULL AND live_from <= :at
                          AND NOT (price = :price AND currency = :currency AND %s)
                        """.formatted(SAME_SPEC))
                .params(params)
                .update();
        jdbc.sql("""
                        INSERT INTO price_observations (ad_id, country, brand_slug, model_slug, manufacture_year, fuel_type,
                                                        transmission, price, currency, live_from)
                        SELECT :adId, :country, :brand, :model, :year, :fuelType, :transmission, :price, :currency, :at
                        WHERE NOT EXISTS (SELECT 1 FROM price_observations WHERE ad_id = :adId AND live_to IS NULL)
                        """)
                .params(params)
                .update();
    }

    @Override
    public void ended(UUID adId, Instant at) {
        jdbc.sql("UPDATE price_observations SET live_to = :at WHERE ad_id = :adId AND live_to IS NULL AND live_from <= :at")
                .param("adId", adId)
                .param("at", Timestamp.from(at))
                .update();
    }

    @Override
    public Optional<Subject> subject(UUID adId) {
        // Tombstones keep the ad's content, so a sold ad still has a history to show.
        return jdbc.sql("""
                        SELECT d.ad_id, d.live, d.country, d.brand_slug, d.model_slug, d.manufacture_year, d.fuel_type,
                               d.transmission, d.currency, d.brand_name, d.model_name, d.price
                        FROM ad_documents d
                        WHERE d.ad_id = :adId AND d.country IS NOT NULL AND d.brand_slug IS NOT NULL
                          AND d.model_slug IS NOT NULL AND d.manufacture_year IS NOT NULL AND d.currency IS NOT NULL
                        """)
                .param("adId", adId)
                .query((rs, rowNum) -> new Subject(rs.getObject("ad_id", UUID.class),
                        new Spec(rs.getString("country"), rs.getString("brand_slug"), rs.getString("model_slug"),
                                rs.getInt("manufacture_year"), rs.getString("fuel_type"), rs.getString("transmission"),
                                rs.getString("currency")),
                        rs.getString("brand_name"), rs.getString("model_name"), rs.getBigDecimal("price"),
                        rs.getBoolean("live")))
                .optional();
    }

    @Override
    public List<Month> months(Spec spec, Instant until) {
        Map<String, Object> params = new HashMap<>();
        params.put("country", spec.country());
        params.put("brand", spec.brand());
        params.put("model", spec.model());
        params.put("year", spec.year());
        params.put("fuelType", spec.fuelType());
        params.put("transmission", spec.transmission());
        params.put("currency", spec.currency());
        params.put("until", Timestamp.from(until));
        // Months are calendar months in UTC. An ad that changed price during a month counts
        // once, at the last price it asked that month.
        return jdbc.sql("""
                        WITH periods AS (
                            SELECT ad_id, price, live_from, coalesce(live_to, :until) AS live_to
                            FROM price_observations
                            WHERE %s AND currency = :currency AND live_from <= :until
                        ),
                        months AS (
                            SELECT generate_series(date_trunc('month', min(live_from) AT TIME ZONE 'UTC'),
                                                   date_trunc('month', CAST(:until AS TIMESTAMPTZ) AT TIME ZONE 'UTC'),
                                                   INTERVAL '1 month') AS month
                            FROM periods
                        ),
                        asks AS (
                            SELECT DISTINCT ON (m.month, p.ad_id) m.month, p.price
                            FROM months m
                            JOIN periods p ON p.live_from < (m.month + INTERVAL '1 month') AT TIME ZONE 'UTC'
                                          AND p.live_to > m.month AT TIME ZONE 'UTC'
                            ORDER BY m.month, p.ad_id, p.live_from DESC
                        )
                        SELECT to_char(month, 'YYYY-MM') AS month,
                               round(avg(price)) AS average,
                               round(CAST(percentile_cont(0.25) WITHIN GROUP (ORDER BY price) AS NUMERIC)) AS low,
                               round(CAST(percentile_cont(0.75) WITHIN GROUP (ORDER BY price) AS NUMERIC)) AS high,
                               count(*) AS ads
                        FROM asks
                        GROUP BY month
                        ORDER BY month
                        """.formatted(SAME_SPEC))
                .params(params)
                .query((rs, rowNum) -> new Month(rs.getString("month"), rs.getBigDecimal("average"),
                        rs.getBigDecimal("low"), rs.getBigDecimal("high"), rs.getInt("ads")))
                .list();
    }
}
