package com.marketwave.rental.infrastructure.search;

import com.marketwave.rental.application.RentalViews.SearchResult;
import com.marketwave.rental.application.RentalViews.VehicleCard;
import com.marketwave.rental.application.port.RentalSearch;
import com.marketwave.rental.domain.DriverOption;
import com.marketwave.rental.domain.Fuel;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.Transmission;
import com.marketwave.rental.domain.VehicleCategory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rental search in SQL: {@code ST_DWithin} on the GiST-indexed location for the radius,
 * {@code ST_Distance} for the distance shown and sorted by. "Free on these days" is worked out in
 * the same query (no accepted booking and no blocked day touches them, and the rental length
 * suits the owner), so filtering and paging agree.
 */
@Component
public class JdbcRentalSearch implements RentalSearch {

    private static final String POINT = "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography";

    private final JdbcClient jdbc;

    public JdbcRentalSearch(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SearchResult search(Query query) {
        boolean near = query.latitude() != null && query.longitude() != null;
        Map<String, Object> params = new HashMap<>();
        List<String> where = new ArrayList<>(List.of("v.status = 'APPROVED'"));
        if (near) {
            params.put("lat", query.latitude());
            params.put("lng", query.longitude());
            params.put("radius", query.radiusKm() * 1000);
            where.add("ST_DWithin(v.location, " + POINT + ", :radius)");
        }
        if (query.category() != null) {
            params.put("category", query.category().name());
            where.add("v.category = :category");
        }
        if (query.from() != null && query.to() != null) {
            params.put("from", query.from());
            params.put("to", query.to());
            params.put("days", RentalVehicle.daysBetween(query.from(), query.to()));
            where.add("NOT EXISTS (SELECT 1 FROM rental_bookings b WHERE b.vehicle_id = v.id AND b.status = 'ACCEPTED' "
                    + "AND b.starts_on <= :to AND b.ends_on >= :from)");
            where.add("NOT EXISTS (SELECT 1 FROM rental_blocks k WHERE k.vehicle_id = v.id AND k.starts_on <= :to AND k.ends_on >= :from)");
            where.add(":days BETWEEN v.min_days AND v.max_days");
        }
        if (query.driver() == Driver.SELF_DRIVE) {
            where.add("v.driver_option IN ('SELF_DRIVE', 'EITHER')");
        } else if (query.driver() == Driver.WITH_DRIVER) {
            where.add("v.driver_option IN ('WITH_DRIVER', 'EITHER')");
        }
        if (query.minSeats() != null) {
            params.put("seats", query.minSeats());
            where.add("v.seats >= :seats");
        }
        if (query.transmission() != null) {
            params.put("transmission", query.transmission().name());
            where.add("v.transmission = :transmission");
        }
        if (query.maxDailyRate() != null) {
            params.put("maxRate", query.maxDailyRate());
            where.add("v.daily_rate <= :maxRate");
        }
        if (query.text() != null && !query.text().isBlank()) {
            params.put("text", "%" + query.text().strip().toLowerCase().replace("%", "\\%").replace("_", "\\_") + "%");
            where.add("(lower(v.title) LIKE :text OR lower(v.make) LIKE :text OR lower(v.model) LIKE :text "
                    + "OR lower(v.city) LIKE :text OR lower(h.name) LIKE :text)");
        }
        String distance = near ? "ST_Distance(v.location, " + POINT + ") / 1000" : "NULL::double precision";
        String order = switch (query.sort()) {
            case PRICE -> "v.daily_rate, v.rating_average DESC NULLS LAST, v.title";
            case DISTANCE -> near ? "distance_km, v.title" : "v.rating_average DESC NULLS LAST, v.rating_count DESC, v.title";
            case RATING -> "v.rating_average DESC NULLS LAST, v.rating_count DESC, v.title";
        };
        params.put("limit", query.size() + 1);
        params.put("offset", query.page() * query.size());

        String sql = """
                SELECT v.id, v.slug, v.title, v.category, v.make, v.model, v.year, v.transmission, v.fuel, v.seats,
                       v.air_conditioned, v.city, v.latitude, v.longitude, v.daily_rate, v.driver_option,
                       v.driver_daily_rate, v.rating_average, v.rating_count, h.name AS host_name, h.slug AS host_slug,
                       (SELECT p.url FROM rental_vehicle_photos p WHERE p.vehicle_id = v.id ORDER BY p.position LIMIT 1) AS image_url,
                       %s AS distance_km
                  FROM rental_vehicles v
                  JOIN rental_hosts h ON h.id = v.host_id
                 WHERE %s
                 ORDER BY %s
                 LIMIT :limit OFFSET :offset""".formatted(distance, String.join(" AND ", where), order);

        List<VehicleCard> rows = jdbc.sql(sql).params(params).query((rs, i) -> card(rs)).list();
        boolean hasMore = rows.size() > query.size();
        return new SearchResult(hasMore ? rows.subList(0, query.size()) : rows, query.page(), hasMore);
    }

    private static VehicleCard card(ResultSet rs) throws SQLException {
        double distance = rs.getDouble("distance_km");
        Double distanceKm = rs.wasNull() ? null : Math.round(distance * 10) / 10.0;
        BigDecimal driverRate = rs.getBigDecimal("driver_daily_rate");
        return new VehicleCard(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("title"),
                VehicleCategory.valueOf(rs.getString("category")), rs.getString("make"), rs.getString("model"),
                rs.getInt("year"), Transmission.valueOf(rs.getString("transmission")), Fuel.valueOf(rs.getString("fuel")),
                rs.getInt("seats"), rs.getBoolean("air_conditioned"), rs.getString("image_url"), rs.getString("city"),
                rs.getDouble("latitude"), rs.getDouble("longitude"), distanceKm, rs.getBigDecimal("daily_rate"),
                DriverOption.valueOf(rs.getString("driver_option")), driverRate, rs.getBigDecimal("rating_average"),
                rs.getInt("rating_count"), rs.getString("host_name"), rs.getString("host_slug"));
    }
}
