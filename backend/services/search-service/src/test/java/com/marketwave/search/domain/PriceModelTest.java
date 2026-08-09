package com.marketwave.search.domain;

import com.marketwave.search.domain.PriceModel.Comparable;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PriceModelTest {

    private static Comparable listed(String price, int year, Integer mileage) {
        return new Comparable(new BigDecimal(price), year, mileage);
    }

    @Test
    void needsAFewComparables() {
        assertThat(PriceModel.estimate(List.of(listed("6500000", 2017, null), listed("6800000", 2017, null)), 2017, null))
                .isEmpty();
    }

    @Test
    void theMedianOfSameYearPricesShrugsOffAnOddAd() {
        var range = PriceModel.estimate(List.of(listed("6500000", 2017, null), listed("6700000", 2017, null),
                listed("6900000", 2017, null), listed("15000000", 2017, null)), 2017, null).orElseThrow();

        assertThat(range.estimate()).isEqualByComparingTo("6800000");
        assertThat(range.low()).isEqualByComparingTo("6650000");
        assertThat(range.high()).isEqualByComparingTo("8930000");
    }

    @Test
    void olderAndHigherMileageComparablesAreAdjustedUp() {
        // A 2016 car with 20,000 km more says the 2017 car is worth about 7% + 3% more.
        double adjusted = PriceModel.adjust(listed("6000000", 2016, 80_000), 2017, 60_000);
        assertThat(adjusted).isCloseTo(6_000_000 / 0.93 * 1.03, within(1.0));
        // A newer one, less.
        assertThat(PriceModel.adjust(listed("6000000", 2018, null), 2017, null)).isCloseTo(5_580_000, within(1.0));
    }

    @Test
    void mileageNeverSwingsAPriceTooFar() {
        assertThat(PriceModel.adjust(listed("6000000", 2017, 400_000), 2017, 10_000)).isCloseTo(7_500_000, within(1.0));
    }

    @Test
    void roundsToSensibleSteps() {
        assertThat(PriceModel.round(6_784_321)).isEqualByComparingTo("6780000");
        assertThat(PriceModel.round(456_789)).isEqualByComparingTo("457000");
    }
}
