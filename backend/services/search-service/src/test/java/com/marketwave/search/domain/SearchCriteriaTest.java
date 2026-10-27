package com.marketwave.search.domain;

import com.marketwave.commons.core.error.BadRequestException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchCriteriaTest {

    private static final GeoPoint KANDY = new GeoPoint(7.2906, 80.6337);

    private final SearchCriteria toyotaAquaHybrid = SearchCriteria.builder()
            .brand("toyota").model("aqua").fuelType("HYBRID").category("cars").bodyType("hatchback").build();

    @Nested
    class Validation {

        @Test
        void blankValuesMeanNotSet() {
            SearchCriteria criteria = SearchCriteria.builder().text("  ").brand("").city(" Kandy ").build();
            assertThat(criteria.hasText()).isFalse();
            assertThat(criteria.brand()).isNull();
            assertThat(criteria.city()).isEqualTo("Kandy");
        }

        @Test
        void rangesMustNotBeInverted() {
            assertThatThrownBy(() -> SearchCriteria.builder().yearMin(2020).yearMax(2010).build())
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("year");
            assertThatThrownBy(() -> SearchCriteria.builder()
                    .priceMin(new BigDecimal("9000000")).priceMax(new BigDecimal("1000000")).build())
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("price");
        }

        @ParameterizedTest
        @CsvSource({"0", "501"})
        void radiusIsBounded(int radius) {
            assertThatThrownBy(() -> SearchCriteria.builder().near(KANDY, radius).build())
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void clearingTheLocationClearsTheRadius() {
            assertThat(SearchCriteria.builder().near(null, 25).build().radiusKm()).isNull();
        }

        @Test
        void coordinatesMustBeOnEarth() {
            assertThatThrownBy(() -> new GeoPoint(91, 0)).isInstanceOf(BadRequestException.class);
            assertThatThrownBy(() -> new GeoPoint(0, Double.NaN)).isInstanceOf(BadRequestException.class);
        }
    }

    @Nested
    class DisjunctiveFacets {

        @Test
        void countingMakesIgnoresTheChosenMakeAndModel() {
            SearchCriteria forBrands = toyotaAquaHybrid.without(Facet.BRAND);
            assertThat(forBrands.brand()).isNull();
            assertThat(forBrands.model()).isNull();
            assertThat(forBrands.fuelType()).isEqualTo("HYBRID");
        }

        @Test
        void countingCategoriesIgnoresTheBodyTypeThatBelongsToIt() {
            SearchCriteria forCategories = toyotaAquaHybrid.without(Facet.CATEGORY);
            assertThat(forCategories.category()).isNull();
            assertThat(forCategories.bodyType()).isNull();
            assertThat(forCategories.brand()).isEqualTo("toyota");
        }

        @Test
        void otherFacetsOnlyDropTheirOwnFilter() {
            assertThat(toyotaAquaHybrid.without(Facet.FUEL_TYPE))
                    .isEqualTo(toyotaAquaHybrid.toBuilder().fuelType(null).build());
            assertThat(toyotaAquaHybrid.without(Facet.MODEL).brand()).isEqualTo("toyota");
        }
    }

    @Nested
    class Sorting {

        @Test
        void defaultsToRelevanceWithKeywordsAndNewestWithout() {
            assertThat(SortOrder.parse(null, SearchCriteria.builder().text("aqua").build())).isEqualTo(SortOrder.RELEVANCE);
            assertThat(SortOrder.parse("", SearchCriteria.builder().build())).isEqualTo(SortOrder.NEWEST);
        }

        @Test
        void acceptsTheUrlForm() {
            assertThat(SortOrder.parse("price-low", SearchCriteria.builder().build())).isEqualTo(SortOrder.PRICE_LOW);
        }

        @Test
        void fallsBackWhenTheOrderNeedsWhatIsMissing() {
            assertThat(SortOrder.parse("nearest", SearchCriteria.builder().build())).isEqualTo(SortOrder.NEWEST);
            assertThat(SortOrder.parse("relevance", SearchCriteria.builder().build())).isEqualTo(SortOrder.NEWEST);
            assertThat(SortOrder.parse("nearest", SearchCriteria.builder().near(KANDY, 25).build()))
                    .isEqualTo(SortOrder.NEAREST);
        }

        @Test
        void rejectsUnknownOrders() {
            assertThatThrownBy(() -> SortOrder.parse("cheapest", SearchCriteria.builder().build()))
                    .isInstanceOf(BadRequestException.class);
        }
    }
}
