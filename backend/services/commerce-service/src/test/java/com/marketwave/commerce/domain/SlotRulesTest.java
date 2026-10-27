package com.marketwave.commerce.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SlotRulesTest {

    @Nested
    class Policy {

        @ParameterizedTest(name = "allowance {0}, used {1}, credits {2} -> {3}")
        @CsvSource({
                "3, 0, 0, FREE",
                "3, 2, 5, FREE",
                "3, 3, 1, CREDIT",
                "0, 0, 2, CREDIT",
                "3, 3, 0, NONE",
                "0, 0, 0, NONE"})
        void freeAllowanceFirstThenCredits(int allowance, long used, int credits, SlotPolicy.Decision expected) {
            assertThat(SlotPolicy.decide(allowance, used, credits)).isEqualTo(expected);
        }
    }

    @Nested
    class Packs {

        @ParameterizedTest(name = "{0} at 1500.00 costs {1}")
        @CsvSource({"SLOTS_1, 1500.00", "SLOTS_5, 6750.00", "SLOTS_10, 12000.00"})
        void biggerPacksCostLessPerSlot(SlotPack pack, String price) {
            assertThat(pack.priceAt(new BigDecimal("1500.00"))).isEqualByComparingTo(price);
        }

        @Test
        void pricesAreRoundedToCents() {
            assertThat(SlotPack.SLOTS_5.priceAt(new BigDecimal("9.99"))).isEqualByComparingTo("44.96");
        }
    }

    @Nested
    class Rules {

        @Test
        void startOnTheFirstOfAMonthAndCostSomething() {
            assertThatThrownBy(() -> new PricingRule("LK", 1, LocalDate.of(2026, 7, 15), 3, new BigDecimal("1500"), "LKR"))
                    .hasMessageContaining("first day");
            assertThatThrownBy(() -> new PricingRule("LK", 1, LocalDate.of(2026, 7, 1), 3, BigDecimal.ZERO, "LKR"))
                    .hasMessageContaining("cost something");
        }
    }

    @Nested
    class Reservations {

        private final SlotReservation reservation = new SlotReservation(UUID.randomUUID(), UUID.randomUUID(), 1, "LK");

        @Test
        void waitUntilAFreeSlotOrCreditIsFoundThenGetUsedUp() {
            assertThat(reservation.isWaiting()).isTrue();
            reservation.reserveFree(LocalDate.of(2026, 7, 1));
            assertThat(reservation.isHeld()).isTrue();
            assertThat(reservation.consume()).isTrue();
            assertThat(reservation.getStatus()).isEqualTo(SlotReservation.Status.CONSUMED);
        }

        @Test
        void releasingGivesBackOnlyAHeldPaidCredit() {
            SlotReservation paid = new SlotReservation(UUID.randomUUID(), UUID.randomUUID(), 1, "LK");
            paid.reserveWithCredit();
            assertThat(paid.release()).isTrue();
            assertThat(paid.release()).isFalse();

            reservation.reserveFree(LocalDate.of(2026, 7, 1));
            assertThat(reservation.release()).isFalse();
            assertThat(reservation.getStatus()).isEqualTo(SlotReservation.Status.RELEASED);
        }

        @Test
        void aUsedSlotIsNotReleased() {
            reservation.reserveWithCredit();
            reservation.consume();
            assertThat(reservation.release()).isFalse();
            assertThat(reservation.getStatus()).isEqualTo(SlotReservation.Status.CONSUMED);
        }

        @Test
        void cannotBeReservedTwice() {
            reservation.reserveFree(LocalDate.of(2026, 7, 1));
            assertThatThrownBy(reservation::reserveWithCredit).isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    class Payments {

        private final Payment payment = new Payment(UUID.randomUUID(), 1, SlotPack.SLOTS_5, new BigDecimal("6750.00"),
                "LKR", "MOCK", "key-12345678", "hash");

        @Test
        void settleOnceOnly() {
            assertThat(payment.succeeded("PH-1", java.time.Instant.now())).isTrue();
            assertThat(payment.succeeded("PH-1", java.time.Instant.now())).isFalse();
            assertThat(payment.failed(Payment.Status.FAILED, "PH-1", "late failure", java.time.Instant.now())).isFalse();
            assertThat(payment.getStatus()).isEqualTo(Payment.Status.SUCCEEDED);
        }
    }
}
