package com.marketwave.station.infrastructure.search;

import com.marketwave.station.application.StationViews.ChargingStats;
import com.marketwave.station.application.StationViews.ConnectorStats;
import com.marketwave.station.application.StationViews.SearchResult;
import com.marketwave.station.application.StationViews.ServiceStats;
import com.marketwave.station.application.StationViews.StationCard;
import com.marketwave.station.application.StationViews.StationStats;
import com.marketwave.station.application.port.StationSearch;
import com.marketwave.station.domain.Connector;
import com.marketwave.station.domain.OpeningHours;
import com.marketwave.station.domain.Station;
import com.marketwave.station.domain.StationType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Finds approved stations with PostGIS: {@code ST_DWithin} on the stations' geography column
 * (GiST-indexed) for the radius, {@code ST_Distance} for the distance shown and sorted by.
 * "Open now" and "has an offer" are worked out in SQL too, so filtering and paging agree.
 */
@Component
public class JdbcStationSearch implements StationSearch {

    private static final String POINT = "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography";

    private final JdbcClient jdbc;

    public JdbcStationSearch(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SearchResult search(Query query) {
        boolean near = query.latitude() != null && query.longitude() != null;
        ZonedDateTime local = query.now().atZone(Station.ZONE);
        LocalDate today = local.toLocalDate();
        Map<String, Object> params = new HashMap<>();
        params.put("day", OpeningHours.code(local.getDayOfWeek()));
        params.put("minute", local.getHour() * 60 + local.getMinute());
        params.put("today", today);

        String open = "EXISTS (SELECT 1 FROM station_hours h WHERE h.station_id = s.id AND h.day = :day "
                + "AND h.opens <= :minute AND h.closes > :minute)";
        String offer = "EXISTS (SELECT 1 FROM offers o WHERE o.station_id = s.id AND :today BETWEEN o.starts_on AND o.ends_on)";
        List<String> where = new ArrayList<>(List.of("s.status = 'APPROVED'"));
        if (near) {
            params.put("lat", query.latitude());
            params.put("lng", query.longitude());
            params.put("radius", query.radiusKm() * 1000);
            where.add("ST_DWithin(s.location, " + POINT + ", :radius)");
        }
        if (!query.types().isEmpty()) {
            params.put("types", query.types().stream().map(Enum::name).toList());
            where.add("EXISTS (SELECT 1 FROM station_types t WHERE t.station_id = s.id AND t.type IN (:types))");
        }
        if (query.connector() != null) {
            params.put("connector", query.connector().name());
            where.add("EXISTS (SELECT 1 FROM station_chargers c WHERE c.station_id = s.id AND c.connector = :connector)");
        }
        if (query.openNow()) {
            where.add(open);
        }
        if (query.withOffer()) {
            where.add(offer);
        }
        if (query.text() != null && !query.text().isBlank()) {
            params.put("text", "%" + query.text().strip().toLowerCase().replace("%", "\\%").replace("_", "\\_") + "%");
            where.add("(lower(s.name) LIKE :text OR lower(s.city) LIKE :text OR EXISTS (SELECT 1 FROM station_services v "
                    + "WHERE v.station_id = s.id AND lower(v.name) LIKE :text))");
        }
        String distance = near ? "ST_Distance(s.location, " + POINT + ") / 1000" : "NULL::double precision";
        String order = query.sort() == Sort.RATING || !near
                ? "s.rating_average DESC NULLS LAST, s.rating_count DESC, s.name"
                : "distance_km, s.name";
        params.put("limit", query.size() + 1);
        params.put("offset", query.page() * query.size());

        String sql = """
                SELECT s.id, s.slug, s.name, s.city, s.cover_url, s.logo_url, s.latitude, s.longitude,
                       s.rating_average, s.rating_count,
                       %s AS distance_km,
                       %s AS open_now,
                       %s AS has_offer,
                       ARRAY(SELECT t.type FROM station_types t WHERE t.station_id = s.id) AS types,
                       ARRAY(SELECT DISTINCT c.connector FROM station_chargers c WHERE c.station_id = s.id) AS connectors,
                       (SELECT max(c.power_kw) FROM station_chargers c WHERE c.station_id = s.id) AS max_power
                  FROM stations s
                 WHERE %s
                 ORDER BY %s
                 LIMIT :limit OFFSET :offset""".formatted(distance, open, offer, String.join(" AND ", where), order);

        List<StationCard> rows = jdbc.sql(sql).params(params).query((rs, i) -> card(rs)).list();
        boolean hasMore = rows.size() > query.size();
        return new SearchResult(hasMore ? rows.subList(0, query.size()) : rows, query.page(), hasMore);
    }

    @Override
    public StationStats stats(Instant now) {
        ServiceStats service = jdbc.sql("""
                        WITH approved AS (
                            SELECT lower(s.city) AS town, s.bookings_open,
                                   EXISTS (SELECT 1 FROM station_types t WHERE t.station_id = s.id AND t.type = 'SERVICE') AS service,
                                   EXISTS (SELECT 1 FROM station_types t WHERE t.station_id = s.id AND t.type = 'WASH') AS wash,
                                   EXISTS (SELECT 1 FROM offers o WHERE o.station_id = s.id
                                           AND :today BETWEEN o.starts_on AND o.ends_on) AS offer
                              FROM stations s
                             WHERE s.status = 'APPROVED')
                        SELECT count(*) FILTER (WHERE service OR wash) AS stations,
                               count(*) FILTER (WHERE service) AS service,
                               count(*) FILTER (WHERE wash) AS wash,
                               count(*) FILTER (WHERE (service OR wash) AND bookings_open) AS bookable,
                               count(*) FILTER (WHERE (service OR wash) AND offer) AS with_offers,
                               count(DISTINCT town) FILTER (WHERE service OR wash) AS towns
                          FROM approved""")
                .param("today", now.atZone(Station.ZONE).toLocalDate())
                .query((rs, i) -> new ServiceStats(rs.getLong("stations"), rs.getLong("service"), rs.getLong("wash"),
                        rs.getLong("bookable"), rs.getLong("with_offers"), rs.getLong("towns")))
                .single();

        String charging = "s.status = 'APPROVED' AND EXISTS "
                + "(SELECT 1 FROM station_types t WHERE t.station_id = s.id AND t.type = 'CHARGING')";
        List<ConnectorStats> connectors = jdbc.sql("""
                        SELECT c.connector, count(DISTINCT s.id) AS stations, sum(c.how_many) AS chargers,
                               max(c.power_kw) AS max_power
                          FROM station_chargers c
                          JOIN stations s ON s.id = c.station_id
                         WHERE %s
                         GROUP BY c.connector""".formatted(charging))
                .query((rs, i) -> new ConnectorStats(Connector.valueOf(rs.getString("connector")), rs.getLong("stations"),
                        rs.getLong("chargers"), rs.getBigDecimal("max_power")))
                .list().stream().sorted(Comparator.comparing(ConnectorStats::connector)).toList();
        long[] places = jdbc.sql("SELECT count(*), count(DISTINCT lower(s.city)) FROM stations s WHERE " + charging)
                .query((rs, i) -> new long[] {rs.getLong(1), rs.getLong(2)}).single();
        long chargers = connectors.stream().mapToLong(ConnectorStats::chargers).sum();
        BigDecimal maxPower = connectors.stream().map(ConnectorStats::maxPowerKw).max(Comparator.naturalOrder()).orElse(null);
        return new StationStats(new ChargingStats(places[0], chargers, maxPower, places[1], connectors), service);
    }

    private static StationCard card(ResultSet rs) throws SQLException {
        double distance = rs.getDouble("distance_km");
        Double distanceKm = rs.wasNull() ? null : Math.round(distance * 10) / 10.0;
        Set<StationType> types = EnumSet.noneOf(StationType.class);
        for (String type : strings(rs.getArray("types"))) {
            types.add(StationType.valueOf(type));
        }
        List<Connector> connectors = Arrays.stream(strings(rs.getArray("connectors"))).map(Connector::valueOf).sorted().toList();
        BigDecimal average = rs.getBigDecimal("rating_average");
        return new StationCard(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), types,
                rs.getString("city"), rs.getString("cover_url"), rs.getString("logo_url"), rs.getDouble("latitude"),
                rs.getDouble("longitude"), distanceKm, average, rs.getInt("rating_count"), rs.getBoolean("open_now"),
                rs.getBoolean("has_offer"), connectors, rs.getBigDecimal("max_power"));
    }

    private static String[] strings(Array array) throws SQLException {
        return array == null ? new String[0] : (String[]) array.getArray();
    }
}
