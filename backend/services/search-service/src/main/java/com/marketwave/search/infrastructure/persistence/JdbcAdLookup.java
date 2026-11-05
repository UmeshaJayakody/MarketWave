package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.AdLookup;
import com.marketwave.search.domain.AdDocument;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.compare.ComparedAd;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads whole ads from the read model for comparisons. Tombstones keep the ad's last details,
 * so a sold vehicle still shows what it was; one that was never live has no slug and isn't found.
 * The read model keeps no description (only its search vectors), so there's none here.
 */
@Component
public class JdbcAdLookup implements AdLookup {

    private static final String SELECT = """
            SELECT ad_id, live, source_event_at, slug, owner_id, store_id, title, category_id, category_slug, category_name,
                   brand_id, brand_slug, brand_name, model_id, model_slug, model_name, body_type_id, body_type_slug,
                   body_type_name, manufacture_year, registration_year, mileage_km, fuel_type, transmission, condition,
                   engine_cc, color, features, price, currency, negotiable, country, city, location_source,
                   ST_Y(location::geometry) AS latitude, ST_X(location::geometry) AS longitude, cover_image_url, photo_count,
                   published_at, expires_at, availability, expected_arrival, origin_country, NULL::text AS description
              FROM ad_documents
            """;

    private final JdbcClient jdbc;

    public JdbcAdLookup(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ComparedAd> bySlug(String slug) {
        return jdbc.sql(SELECT + " WHERE slug = :slug AND brand_name IS NOT NULL ORDER BY source_event_at DESC LIMIT 1")
                .param("slug", slug)
                .query((rs, rowNum) -> map(rs))
                .optional();
    }

    @Override
    public Optional<ComparedAd> byId(UUID adId) {
        return jdbc.sql(SELECT + " WHERE ad_id = :adId AND brand_name IS NOT NULL")
                .param("adId", adId)
                .query((rs, rowNum) -> map(rs))
                .optional();
    }

    private static ComparedAd map(ResultSet rs) throws SQLException {
        double latitude = rs.getDouble("latitude");
        GeoPoint location = rs.wasNull() ? null : new GeoPoint(latitude, rs.getDouble("longitude"));
        String source = rs.getString("location_source");
        Timestamp published = rs.getTimestamp("published_at");
        Timestamp expires = rs.getTimestamp("expires_at");
        java.sql.Date arrival = rs.getDate("expected_arrival");
        AdDocument document = new AdDocument(
                rs.getObject("ad_id", UUID.class), rs.getString("slug"), rs.getObject("owner_id", UUID.class),
                rs.getObject("store_id", UUID.class), rs.getString("title"), rs.getString("description"),
                rs.getInt("category_id"), rs.getString("category_slug"), rs.getString("category_name"),
                rs.getInt("brand_id"), rs.getString("brand_slug"), rs.getString("brand_name"),
                rs.getInt("model_id"), rs.getString("model_slug"), rs.getString("model_name"),
                rs.getObject("body_type_id", Integer.class), rs.getString("body_type_slug"), rs.getString("body_type_name"),
                rs.getInt("manufacture_year"), rs.getObject("registration_year", Integer.class),
                rs.getObject("mileage_km", Integer.class), rs.getString("fuel_type"), rs.getString("transmission"),
                rs.getString("condition"), rs.getObject("engine_cc", Integer.class), rs.getString("color"),
                features(rs.getArray("features")), rs.getBigDecimal("price"), rs.getString("currency"),
                Boolean.TRUE.equals(rs.getObject("negotiable", Boolean.class)), rs.getString("country"), rs.getString("city"),
                location, source == null ? null : AdDocument.LocationSource.valueOf(source), rs.getString("cover_image_url"),
                rs.getInt("photo_count"), published == null ? null : published.toInstant(),
                expires == null ? null : expires.toInstant(), rs.getString("availability"),
                arrival == null ? null : arrival.toLocalDate(), rs.getString("origin_country"));
        Instant eventAt = rs.getTimestamp("source_event_at").toInstant();
        return new ComparedAd(document, rs.getBoolean("live"), eventAt);
    }

    private static List<String> features(Array array) throws SQLException {
        return array == null ? List.of() : Arrays.asList((String[]) array.getArray());
    }
}
