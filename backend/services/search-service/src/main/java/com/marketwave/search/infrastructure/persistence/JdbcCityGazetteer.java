package com.marketwave.search.infrastructure.persistence;

import com.marketwave.commons.core.text.Slugs;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.domain.City;
import com.marketwave.search.domain.GeoPoint;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class JdbcCityGazetteer implements CityGazetteer {

    private static final String SELECT = """
            SELECT country, slug, name, district, ST_Y(location::geometry) AS latitude,
                   ST_X(location::geometry) AS longitude
            FROM cities""";

    /** Free-text city names on ads ("Kandi") resolve to a gazetteer entry only above this trigram similarity. */
    private static final double RESOLVE_THRESHOLD = 0.5;
    /** "Near me" names the closest city only if it is reasonably close. */
    private static final double NEAREST_MAX_METERS = 100_000;

    private static final RowMapper<City> CITY = (rs, rowNum) -> new City(rs.getString("country"), rs.getString("slug"),
            rs.getString("name"), rs.getString("district"),
            new GeoPoint(rs.getDouble("latitude"), rs.getDouble("longitude")));

    private final JdbcClient jdbc;

    public JdbcCityGazetteer(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<City> bySlug(String country, String slug) {
        return jdbc.sql(SELECT + " WHERE country = :country AND slug = :slug")
                .param("country", country)
                .param("slug", slug)
                .query(CITY)
                .optional();
    }

    @Override
    public Optional<City> resolve(String country, String name) {
        if (country == null || name == null || name.isBlank()) {
            return Optional.empty();
        }
        Optional<City> exact = jdbc.sql(SELECT + " WHERE country = :country AND (lower(name) = :name OR slug = :slug)")
                .param("country", country)
                .param("name", name.strip().toLowerCase(Locale.ROOT))
                .param("slug", Slugs.slugify(name))
                .query(CITY)
                .optional();
        if (exact.isPresent()) {
            return exact;
        }
        return jdbc.sql(SELECT + """
                         WHERE country = :country AND similarity(lower(name), :name) >= :threshold
                        ORDER BY similarity(lower(name), :name) DESC LIMIT 1""")
                .param("country", country)
                .param("name", name.strip().toLowerCase(Locale.ROOT))
                .param("threshold", RESOLVE_THRESHOLD)
                .query(CITY)
                .optional();
    }

    @Override
    public List<City> search(String input, String country, int limit) {
        if (input.isBlank()) {
            // Seed order puts the main cities first.
            return jdbc.sql(SELECT + " WHERE country = :country ORDER BY id LIMIT :limit")
                    .param("country", country)
                    .param("limit", limit)
                    .query(CITY)
                    .list();
        }
        String text = input.strip().toLowerCase(Locale.ROOT);
        return jdbc.sql(SELECT + """
                         WHERE country = :country
                          AND (lower(name) LIKE :prefix ESCAPE '\\' OR similarity(lower(name), :text) >= 0.3)
                        ORDER BY lower(name) LIKE :prefix ESCAPE '\\' DESC, similarity(lower(name), :text) DESC, name
                        LIMIT :limit""")
                .param("country", country)
                .param("prefix", JdbcSearchIndex.escapeLike(text) + "%")
                .param("text", text)
                .param("limit", limit)
                .query(CITY)
                .list();
    }

    @Override
    public Optional<City> nearest(GeoPoint point) {
        return jdbc.sql(SELECT + """
                         WHERE ST_DWithin(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :max)
                        ORDER BY ST_Distance(location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography)
                        LIMIT 1""")
                .param("lat", point.latitude())
                .param("lng", point.longitude())
                .param("max", NEAREST_MAX_METERS)
                .query(CITY)
                .optional();
    }
}
