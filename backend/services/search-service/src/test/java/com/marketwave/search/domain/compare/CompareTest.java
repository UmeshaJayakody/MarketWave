package com.marketwave.search.domain.compare;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.search.domain.AdDocument;
import com.marketwave.search.domain.compare.Differences.Difference;
import com.marketwave.search.domain.compare.Differences.Side;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompareTest {

    static AdDocument car(String price, int year, Integer mileage, String condition, Integer engineCc, List<String> features) {
        return new AdDocument(UUID.randomUUID(), "slug", UUID.randomUUID(), null, "Toyota Aqua", null, 1, "cars", "Cars",
                1, "toyota", "Toyota", 1, "aqua", "Aqua", null, null, null, year, null, mileage, "HYBRID", "AUTOMATIC",
                condition, engineCc, null, features, new BigDecimal(price), "LKR", true, "LK", "Kandy", null, null, null, 0,
                null, null, null, null, null);
    }

    @Nested
    class Pairs {

        @Test
        void eitherOrderIsTheSamePair() {
            UUID one = UUID.fromString("00000000-0000-0000-0000-00000000000a");
            UUID other = UUID.fromString("ffffffff-0000-0000-0000-00000000000b");
            assertThat(Pair.of(one, other)).isEqualTo(Pair.of(other, one));
            assertThat(Pair.of(other, one).startsWith(one)).isTrue();
        }

        @Test
        void aVehicleIsntComparedWithItself() {
            UUID one = UUID.randomUUID();
            assertThatThrownBy(() -> Pair.of(one, one)).isInstanceOf(BadRequestException.class).hasMessageContaining("two different");
        }
    }

    @Nested
    class TheDifferences {

        @Test
        void cheaperNewerFewerKilometresBetterConditionMoreFeatures() {
            AdDocument left = car("6450000", 2017, 68_000, "USED", 1500, List.of("Reverse camera"));
            AdDocument right = car("6900000", 2018, 45_000, "RECONDITIONED", 1300, List.of("Reverse camera", "Push start", "Alloys"));
            List<Difference> differences = Differences.between(left, right);
            assertThat(differences).extracting(Difference::fact)
                    .containsExactly("price", "year", "mileage", "condition", "features", "engine");
            assertThat(differences).extracting(Difference::better)
                    .containsExactly(Side.LEFT, Side.RIGHT, Side.RIGHT, Side.RIGHT, Side.RIGHT, null);
            assertThat(differences.getFirst().by()).isEqualByComparingTo("450000");
            assertThat(differences.get(4).by()).isEqualByComparingTo("2");
        }

        @Test
        void whatIsTheSameOrUnknownIsLeftOut() {
            AdDocument left = car("6450000", 2017, null, "USED", null, List.of());
            AdDocument right = car("6450000", 2017, 45_000, "USED", 1300, List.of());
            assertThat(Differences.between(left, right)).isEmpty();
        }
    }

    @Nested
    class WriteUps {

        static WriteUp of(String summary, List<String> firstPros, String verdict) {
            return new WriteUp(summary, firstPros, List.of(), List.of(), List.of(), List.of("Newer"), List.of(), List.of(),
                    List.of(), List.of(), verdict, "Cheaper to buy.");
        }

        @Test
        void tidiedForStoring() {
            WriteUp messy = of("  The first is   cheaper. ", List.of(" Costs less ", "", "a", "b", "c", "d", "e"), "first ");
            WriteUp tidy = messy.cleaned().orElseThrow();
            assertThat(tidy.summary()).isEqualTo("The first is cheaper.");
            assertThat(tidy.firstPros()).hasSize(WriteUp.MAX_ITEMS).first().isEqualTo("Costs less");
            assertThat(tidy.verdict()).isEqualTo("FIRST");
            assertThat(of("Fine.", List.of(), "maybe").cleaned().orElseThrow().verdict()).isEqualTo("DEPENDS");
        }

        @Test
        void nothingSaidIsNothingStored() {
            assertThat(of(" ", List.of("Costs less"), "FIRST").cleaned()).isEmpty();
            assertThat(new WriteUp("Summary.", null, null, null, null, null, null, null, null, null, "FIRST", null).cleaned()).isEmpty();
        }

        @Test
        void turnedRoundForThePage() {
            WriteUp swapped = of("Summary.", List.of("Costs less"), "FIRST").swapped();
            assertThat(swapped.secondPros()).containsExactly("Costs less");
            assertThat(swapped.firstPros()).containsExactly("Newer");
            assertThat(swapped.verdict()).isEqualTo("SECOND");
            assertThat(of("Summary.", List.of("x"), "DEPENDS").swapped().verdict()).isEqualTo("DEPENDS");
        }
    }

    @Nested
    class Grounding {

        private final WriteUpGrounding grounding = WriteUpGrounding.from("""
                FIRST: 2017 Toyota Aqua
                  Price: Rs 6,450,000, negotiable
                  Mileage: 68,000 km
                  Engine: 1,500 cc
                SECOND: 2018 Honda Fit
                  Price: Rs 6,900,000
                DIFFERENCES:
                - FIRST is Rs 450,000 cheaper
                """);

        @ParameterizedTest
        @ValueSource(strings = {
                "The 2017 Aqua costs Rs 6,450,000.",
                "About 6.45 million, so 450k less than the 2018 Fit.",
                "Its 1500cc engine has done 68,000 km.",
                "Two years newer, five seats, 4x4.",
                "No numbers at all."})
        void numbersFromTheFactsPass(String text) {
            assertThat(grounding.supports(text)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "It does 25 km a litre.",
                "Expect Rs 120,000 a year in servicing.",
                "Built from 2011 to 2019.",
                "Worth 7.2 million in two years."})
        void madeUpNumbersDont(String text) {
            assertThat(grounding.supports(text)).isFalse();
        }

        @Test
        void unsupportedItemsAreDroppedAndAnUnsupportedSummaryFailsIt() {
            WriteUp writeUp = WriteUps.of("The Aqua is Rs 450,000 cheaper.", List.of("Costs less", "Does 25 km a litre"), "FIRST");
            assertThat(grounding.ground(writeUp).orElseThrow().firstPros()).containsExactly("Costs less");
            assertThat(grounding.ground(WriteUps.of("Saves Rs 90,000 a year.", List.of("Costs less"), "FIRST"))).isEmpty();
        }
    }
}
