package com.marketwave.search.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.search.application.port.CityGazetteer;
import com.marketwave.search.domain.City;
import com.marketwave.search.domain.GeoPoint;
import com.marketwave.search.domain.SearchCriteria;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CriteriaParserTest {

    private static final City KANDY = new City("LK", "kandy", "Kandy", "Kandy", new GeoPoint(7.2906, 80.6337));

    private final CityGazetteer gazetteer = new CityGazetteer() {
        @Override
        public Optional<City> bySlug(String country, String slug) {
            return "LK".equals(country) && "kandy".equals(slug) ? Optional.of(KANDY) : Optional.empty();
        }

        @Override
        public Optional<City> resolve(String country, String name) {
            return Optional.empty();
        }

        @Override
        public List<City> search(String input, String country, int limit) {
            return List.of();
        }

        @Override
        public Optional<City> nearest(GeoPoint point) {
            return Optional.empty();
        }
    };

    private final CriteriaParser parser = new CriteriaParser(gazetteer);

    @Test
    void readsTheVehiclesPageUrl() {
        SearchCriteria criteria = parser.parse(Map.of(
                "q", "g grade", "brand", "Toyota", "model", "aqua", "fuel", "plugin-hybrid", "condition", "USED",
                "priceMax", "7000000", "yearMin", "2015", "country", "lk"));

        assertThat(criteria).isEqualTo(SearchCriteria.builder()
                .text("g grade").brand("toyota").model("aqua").fuelType("PLUGIN_HYBRID").condition("USED")
                .priceMax(new BigDecimal("7000000")).yearMin(2015).country("LK").build());
    }

    @Test
    void filtersToPreOrders() {
        assertThat(parser.parse(Map.of("availability", "pre_order")).availability()).isEqualTo("PRE_ORDER");
        assertThat(CriteriaParser.canonical(Map.of("availability", "PRE_ORDER", "brand", "byd"), List.of()))
                .isEqualTo("brand=byd&availability=PRE_ORDER");
    }

    @Test
    void placesANamedCityWithTheDefaultRadius() {
        SearchCriteria criteria = parser.parse(Map.of("near", "kandy"));
        assertThat(criteria.near()).isEqualTo(KANDY.location());
        assertThat(criteria.radiusKm()).isEqualTo(CriteriaParser.DEFAULT_RADIUS_KM);
    }

    @Test
    void acceptsCoordinatesWithARadius() {
        SearchCriteria criteria = parser.parse(Map.of("lat", "6.9271", "lng", "79.8612", "radiusKm", "10"));
        assertThat(criteria.near()).isEqualTo(new GeoPoint(6.9271, 79.8612));
        assertThat(criteria.radiusKm()).isEqualTo(10);
    }

    @Test
    void rejectsWhatItCannotRead() {
        assertThatThrownBy(() -> parser.parse(Map.of("near", "atlantis")))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("atlantis");
        assertThatThrownBy(() -> parser.parse(Map.of("lat", "6.9")))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> parser.parse(Map.of("priceMax", "cheap")))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> parser.parse(Map.of("brand", "toyota'; drop table ad_documents;--")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void canonicalQueryIsTheSameForTheSameSearch() {
        String one = CriteriaParser.canonical(Map.of("model", "aqua", "brand", "toyota", "cursor", "abc", "q", " "), List.of());
        String two = CriteriaParser.canonical(Map.of("brand", "toyota", "model", "aqua"), List.of());
        assertThat(one).isEqualTo(two).isEqualTo("brand=toyota&model=aqua");
    }
}
