package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.ComparableAds;
import com.marketwave.search.domain.PriceModel;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcComparableAds implements ComparableAds {

    private final JdbcClient jdbc;

    public JdbcComparableAds(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Found find(Similarity similarity, int limit) {
        SqlFilter filter = SqlFilter.live()
                .equal("d.country", "country", similarity.country())
                .equal("d.brand_slug", "brand", similarity.brand())
                .equal("d.model_slug", "model", similarity.model())
                .equal("d.body_type_slug", "bodyType", similarity.bodyType())
                .equal("d.fuel_type", "fuelType", similarity.fuelType())
                .compare("d.manufacture_year", ">=", "yearFrom", similarity.yearFrom())
                .compare("d.manufacture_year", "<=", "yearTo", similarity.yearTo())
                .and("d.price > 0");
        Map<String, Object> params = new HashMap<>(filter.params());
        if (similarity.excludeAdId() != null) {
            filter.and("d.ad_id <> :excludeAdId");
            params.put("excludeAdId", similarity.excludeAdId());
        }
        params.put("middleYear", (similarity.yearFrom() + similarity.yearTo()) / 2);
        params.put("limit", limit);
        List<PriceModel.Comparable> comparables = new ArrayList<>();
        String[] names = new String[4];
        jdbc.sql("""
                        SELECT d.price, d.manufacture_year, d.mileage_km, d.currency, d.brand_name, d.model_name, d.body_type_name
                        FROM ad_documents d WHERE %s
                        ORDER BY abs(d.manufacture_year - :middleYear), d.published_at DESC
                        LIMIT :limit
                        """.formatted(filter.sql()))
                .params(params)
                .query(rs -> {
                    comparables.add(new PriceModel.Comparable(rs.getBigDecimal("price"), rs.getInt("manufacture_year"),
                            rs.getObject("mileage_km", Integer.class)));
                    if (names[0] == null) {
                        names[0] = rs.getString("currency");
                        names[1] = rs.getString("brand_name");
                        names[2] = rs.getString("model_name");
                        names[3] = rs.getString("body_type_name");
                    }
                });
        return new Found(comparables, names[0], names[1], names[2], names[3]);
    }

    @Override
    public Optional<Subject> subject(UUID adId) {
        return jdbc.sql("""
                        SELECT d.ad_id, d.country, d.brand_slug, d.model_slug, d.body_type_slug, d.manufacture_year,
                               d.mileage_km, d.fuel_type, d.price, d.currency
                        FROM ad_documents d WHERE d.ad_id = :adId AND d.live AND d.brand_slug IS NOT NULL
                        """)
                .param("adId", adId)
                .query((rs, rowNum) -> new Subject(rs.getObject("ad_id", UUID.class), rs.getString("country"),
                        rs.getString("brand_slug"), rs.getString("model_slug"), rs.getString("body_type_slug"),
                        rs.getInt("manufacture_year"), rs.getObject("mileage_km", Integer.class), rs.getString("fuel_type"),
                        rs.getBigDecimal("price"), rs.getString("currency")))
                .optional();
    }
}
