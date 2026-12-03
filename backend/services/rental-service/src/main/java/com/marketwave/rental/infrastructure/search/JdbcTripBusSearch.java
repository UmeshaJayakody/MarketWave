package com.marketwave.rental.infrastructure.search;

import com.marketwave.rental.application.TripViews.BusCard;
import com.marketwave.rental.application.TripViews.BusSearchResult;
import com.marketwave.rental.application.port.TripBusSearch;
import com.marketwave.rental.domain.Amenity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Trip bus search in SQL, like {@link JdbcRentalSearch}: {@code ST_DWithin} for the radius from
 * the bus's base town, and "free on these days" (no confirmed trip touches them) in the same
 * query, so filtering and paging agree.
 */
@Component
public class JdbcTripBusSearch implements TripBusSearch {

    private static final String POINT = "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography";

    private final JdbcClient jdbc;

    public JdbcTripBusSearch(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public BusSearchResult search(Query query) {
        boolean near = query.latitude() != null && query.longitude() != null;
        Map<String, Object> params = new HashMap<>();
        List<String> where = new ArrayList<>(List.of("b.status = 'APPROVED'"));
        if (near) {
            params.put("lat", query.latitude());
            params.put("lng", query.longitude());
            params.put("radius", query.radiusKm() * 1000);
            where.add("ST_DWithin(b.location, " + POINT + ", :radius)");
        }
        if (query.from() != null && query.to() != null) {
            params.put("from", query.from());
            params.put("to", query.to());
            where.add("NOT EXISTS (SELECT 1 FROM trip_requests r WHERE r.bus_id = b.id AND r.status = 'CONFIRMED' "
                    + "AND r.starts_on <= :to AND r.ends_on >= :from)");
        }
        if (query.minSeats() != null) {
            params.put("seats", query.minSeats());
            where.add("b.seats >= :seats");
        }
        if (!query.amenities().isEmpty()) {
            params.put("amenities", query.amenities().stream().map(Amenity::name).toList());
            params.put("amenityCount", query.amenities().size());
            where.add("(SELECT count(*) FROM trip_bus_amenities a WHERE a.bus_id = b.id AND a.amenity IN (:amenities)) = :amenityCount");
        }
        if (query.maxPerKm() != null) {
            params.put("maxRate", query.maxPerKm());
            where.add("b.per_km_rate <= :maxRate");
        }
        if (query.text() != null && !query.text().isBlank()) {
            params.put("text", "%" + query.text().strip().toLowerCase().replace("%", "\\%").replace("_", "\\_") + "%");
            where.add("(lower(b.name) LIKE :text OR lower(b.make) LIKE :text OR lower(b.model) LIKE :text "
                    + "OR lower(b.city) LIKE :text OR lower(h.name) LIKE :text)");
        }
        String distance = near ? "ST_Distance(b.location, " + POINT + ") / 1000" : "NULL::double precision";
        String order = switch (query.sort()) {
            case PRICE -> "b.per_km_rate, b.rating_average DESC NULLS LAST, b.name";
            case SEATS -> "b.seats DESC, b.name";
            case DISTANCE -> near ? "distance_km, b.name" : "b.rating_average DESC NULLS LAST, b.rating_count DESC, b.name";
            case RATING -> "b.rating_average DESC NULLS LAST, b.rating_count DESC, b.name";
        };
        params.put("limit", query.size() + 1);
        params.put("offset", query.page() * query.size());

        String sql = """
                SELECT b.id, b.slug, b.name, b.make, b.model, b.year, b.seats, b.layout, b.city, b.latitude, b.longitude,
                       b.per_km_rate, b.rating_average, b.rating_count, h.name AS host_name, h.slug AS host_slug,
                       d.name AS driver_name, d.years_experience AS driver_years,
                       ARRAY(SELECT a.amenity FROM trip_bus_amenities a WHERE a.bus_id = b.id ORDER BY a.amenity) AS amenities,
                       (SELECT p.url FROM trip_bus_photos p WHERE p.bus_id = b.id ORDER BY p.position LIMIT 1) AS image_url,
                       %s AS distance_km
                  FROM trip_buses b
                  JOIN rental_hosts h ON h.id = b.host_id
                  JOIN trip_crew d ON d.id = b.driver_id
                 WHERE %s
                 ORDER BY %s
                 LIMIT :limit OFFSET :offset""".formatted(distance, String.join(" AND ", where), order);

        List<BusCard> rows = jdbc.sql(sql).params(params).query((rs, i) -> card(rs)).list();
        boolean hasMore = rows.size() > query.size();
        return new BusSearchResult(hasMore ? rows.subList(0, query.size()) : rows, query.page(), hasMore);
    }

    private static BusCard card(ResultSet rs) throws SQLException {
        double distance = rs.getDouble("distance_km");
        Double distanceKm = rs.wasNull() ? null : Math.round(distance * 10) / 10.0;
        return new BusCard(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), rs.getString("make"),
                rs.getString("model"), rs.getInt("year"), rs.getInt("seats"), rs.getString("layout"),
                amenities(rs.getArray("amenities")), rs.getString("image_url"), rs.getString("city"), rs.getDouble("latitude"),
                rs.getDouble("longitude"), distanceKm, rs.getBigDecimal("per_km_rate"), rs.getBigDecimal("rating_average"),
                rs.getInt("rating_count"), rs.getString("host_name"), rs.getString("host_slug"), rs.getString("driver_name"),
                rs.getInt("driver_years"));
    }

    private static Set<Amenity> amenities(Array array) throws SQLException {
        if (array == null) {
            return Set.of();
        }
        return Arrays.stream((String[]) array.getArray()).map(Amenity::valueOf).collect(Collectors.toUnmodifiableSet());
    }
}
