package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RentalVehicleTest {

    static final LocalDate TODAY = LocalDate.of(2026, 10, 27);
    static final Instant NOW = TODAY.atTime(9, 0).atZone(RentalVehicle.ZONE).toInstant();

    static Host host() {
        return new Host(UUID.randomUUID(), "kandy-car-rentals-kandy", new Host.Profile("Kandy Car Rentals", HostKind.BUSINESS,
                "Family-run since 2005.", null, null, "081 222 3333", "077 123 4567", "rent@example.com",
                "No. 5, Lake Road", "Kandy", 7.2906, 80.6337));
    }

    static RentalVehicle.Profile profile(DriverOption driver, BigDecimal weekly) {
        return new RentalVehicle.Profile("Toyota Axio 2018, automatic", VehicleCategory.CAR, "Toyota", "Axio", 2018,
                Transmission.AUTOMATIC, Fuel.HYBRID, 5, 2, true, List.of("Bluetooth", " ", "Reverse camera"), List.of(),
                "Clean and economical.", "Kandy", 7.2906, 80.6337, new BigDecimal("8000"), weekly, 150,
                new BigDecimal("40"), new BigDecimal("25000"), driver,
                driver == DriverOption.SELF_DRIVE ? null : new BigDecimal("3500"), 23, 2, "No smoking", 1, 30);
    }

    static RentalVehicle approved(DriverOption driver, BigDecimal weekly) {
        RentalVehicle vehicle = new RentalVehicle(host(), "toyota-axio-kandy", profile(driver, weekly), NOW);
        vehicle.approve(NOW);
        return vehicle;
    }

    @Nested
    class Prices {

        @ParameterizedTest(name = "{0} to {1}: {2} days, Rs {3}")
        @CsvSource({
                "2026-11-01, 2026-11-01, 1, 8000",     // same day counts as one
                "2026-11-01, 2026-11-04, 3, 24000",
                "2026-11-01, 2026-11-08, 7, 45000",    // a full week at the weekly rate
                "2026-11-01, 2026-11-10, 9, 61000",    // a week and two days
                "2026-11-01, 2026-11-14, 13, 90000"})  // the six extra days would cost more than a week
        void fullWeeksAtTheWeeklyRateAndTheRestNeverMoreThanAWeek(LocalDate from, LocalDate to, int days, int amount) {
            RentalVehicle.Quote quote = approved(DriverOption.SELF_DRIVE, new BigDecimal("45000")).quote(from, to, false);
            assertThat(quote.days()).isEqualTo(days);
            assertThat(quote.vehicleAmount()).isEqualByComparingTo(String.valueOf(amount));
            assertThat(quote.driverAmount()).isEqualByComparingTo("0");
            assertThat(quote.deposit()).isEqualByComparingTo("25000");
        }

        @Test
        void theDriverIsPaidPerDay() {
            RentalVehicle.Quote quote = approved(DriverOption.EITHER, null)
                    .quote(TODAY.plusDays(3), TODAY.plusDays(6), true);
            assertThat(quote.vehicleAmount()).isEqualByComparingTo("24000");
            assertThat(quote.driverAmount()).isEqualByComparingTo("10500");
            assertThat(quote.total()).isEqualByComparingTo("34500");
        }
    }

    @Nested
    class Requests {

        @Test
        void daysMustBeAheadAndWithinTheOwnersLimits() {
            RentalVehicle vehicle = approved(DriverOption.SELF_DRIVE, null);
            vehicle.checkRequest(TODAY, TODAY.plusDays(2), false, TODAY);
            assertThatThrownBy(() -> vehicle.checkRequest(TODAY.minusDays(1), TODAY, false, TODAY))
                    .hasFieldOrPropertyWithValue("code", "INVALID_DATES");
            assertThatThrownBy(() -> vehicle.checkRequest(TODAY.plusDays(3), TODAY.plusDays(1), false, TODAY))
                    .hasFieldOrPropertyWithValue("code", "INVALID_DATES");
            assertThatThrownBy(() -> vehicle.checkRequest(TODAY.plusDays(1), TODAY.plusDays(40), false, TODAY))
                    .hasFieldOrPropertyWithValue("code", "INVALID_DAYS");
        }

        @Test
        void theDriverOptionIsTheOwners() {
            assertThatThrownBy(() -> approved(DriverOption.SELF_DRIVE, null).checkRequest(TODAY, TODAY.plusDays(1), true, TODAY))
                    .hasFieldOrPropertyWithValue("code", "DRIVER_OPTION");
            assertThatThrownBy(() -> approved(DriverOption.WITH_DRIVER, null).checkRequest(TODAY, TODAY.plusDays(1), false, TODAY))
                    .hasMessageContaining("comes with the owner's driver");
            approved(DriverOption.EITHER, null).checkRequest(TODAY, TODAY.plusDays(1), true, TODAY);
        }

        @Test
        void onlyAnApprovedVehicleTakesRequests() {
            RentalVehicle pending = new RentalVehicle(host(), "x", profile(DriverOption.EITHER, null), NOW);
            assertThatThrownBy(() -> pending.checkRequest(TODAY, TODAY.plusDays(1), false, TODAY))
                    .hasFieldOrPropertyWithValue("code", "NOT_AVAILABLE");
        }
    }

    @Nested
    class Profiles {

        @Test
        void everyProblemIsListedAtOnce() {
            RentalVehicle.Profile bad = new RentalVehicle.Profile("A", null, "", "", 1900, null, null, 0, -1, false, null,
                    List.of("ftp://x"), null, "K", 51.5, -0.1, new BigDecimal("10"), null, 5, null, null,
                    DriverOption.WITH_DRIVER, null, 10, null, null, 0, 0);
            assertThatThrownBy(() -> bad.validated(2026)).isInstanceOf(BadRequestException.class)
                    .satisfies(error -> assertThat(((BadRequestException) error).details().get("violations"))
                            .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                            .hasSizeGreaterThan(10)
                            .anyMatch(v -> v.toString().startsWith("driverDailyRate"))
                            .anyMatch(v -> v.toString().startsWith("location"))
                            .anyMatch(v -> v.toString().startsWith("photos")));
        }

        @Test
        void blankFeaturesAreDroppedAndASelfDriveVehicleHasNoDriverRate() {
            RentalVehicle vehicle = approved(DriverOption.SELF_DRIVE, null);
            assertThat(vehicle.getFeatures()).containsExactly("Bluetooth", "Reverse camera");
            assertThat(vehicle.getDriverDailyRate()).isNull();
            assertThat(vehicle.getSlug()).startsWith("toyota-axio-kandy-");
            assertThat(vehicle.getOwnerId()).isNotNull();
        }

        @Test
        void anAdminApprovesOnceAndTheOwnerPausesIt() {
            RentalVehicle vehicle = new RentalVehicle(host(), "x", profile(DriverOption.EITHER, null), NOW);
            vehicle.reject("Add photos of the inside");
            assertThatThrownBy(() -> vehicle.approve(NOW)).isInstanceOf(BusinessRuleException.class);
            vehicle.resubmit(NOW);
            vehicle.approve(NOW);
            vehicle.pause();
            assertThat(vehicle.isVisible()).isFalse();
            vehicle.resume();
            assertThat(vehicle.isVisible()).isTrue();
            vehicle.suspend("Reported as not available");
            assertThatThrownBy(vehicle::resume).hasFieldOrPropertyWithValue("code", "NOT_PAUSED");
        }
    }

    @Nested
    class Bookings {

        RentalBooking booking(LocalDate from, LocalDate to) {
            RentalVehicle vehicle = approved(DriverOption.EITHER, null);
            return new RentalBooking(new RentalBooking.Request(vehicle, UUID.randomUUID(), "Nimal", "nimal@example.com",
                    " 077 765 4321 ", from, to, 9 * 60, 18 * 60, true, " Kandy railway station ", "  ",
                    vehicle.quote(from, to, true), "key-12345678"));
        }

        @Test
        void theOwnerAcceptsRecordsTheDepositAndCompletesIt() {
            RentalBooking booking = booking(TODAY.plusDays(2), TODAY.plusDays(4));
            assertThat(booking.getRenterPhone()).isEqualTo("077 765 4321");
            assertThat(booking.getPickupPlace()).isEqualTo("Kandy railway station");
            assertThat(booking.getMessage()).isNull();
            assertThat(booking.getTotal()).isEqualByComparingTo("23000");

            assertThatThrownBy(() -> booking.recordDeposit(new BigDecimal("25000"), null, TODAY, TODAY))
                    .hasFieldOrPropertyWithValue("code", "BOOKING_CLOSED");
            booking.accept(" Bring your licence ");
            assertThat(booking.getOwnerMessage()).isEqualTo("Bring your licence");
            booking.recordDeposit(new BigDecimal("25000"), "Bank transfer 7781", TODAY, TODAY);
            assertThat(booking.isReviewableOn(TODAY)).isFalse();
            assertThatThrownBy(() -> booking.complete(TODAY, NOW)).hasMessageContaining("hasn't started");
            booking.complete(TODAY.plusDays(4), NOW);
            assertThat(booking.isReviewableOn(TODAY.plusDays(4))).isTrue();
        }

        @Test
        void theRenterCancelsBeforeThePickupDayOnly() {
            RentalBooking booking = booking(TODAY.plusDays(1), TODAY.plusDays(2));
            assertThatThrownBy(() -> booking.cancel(TODAY.plusDays(1))).hasMessageContaining("already started");
            booking.cancel(TODAY);
            assertThat(booking.getStatus()).isEqualTo(RentalBooking.Status.CANCELLED);
        }

        @Test
        void daysOverlapWhenAnyDayIsShared() {
            RentalBooking booking = booking(TODAY.plusDays(5), TODAY.plusDays(7));
            assertThat(booking.overlaps(TODAY.plusDays(7), TODAY.plusDays(9))).isTrue();
            assertThat(booking.overlaps(TODAY.plusDays(1), TODAY.plusDays(5))).isTrue();
            assertThat(booking.overlaps(TODAY.plusDays(8), TODAY.plusDays(9))).isFalse();
            Block block = new Block(UUID.randomUUID(), TODAY.plusDays(10), TODAY.plusDays(10), "Service", TODAY);
            assertThat(block.overlaps(TODAY.plusDays(9), TODAY.plusDays(10))).isTrue();
            assertThatThrownBy(() -> new Block(UUID.randomUUID(), TODAY.minusDays(3), TODAY.minusDays(1), null, TODAY))
                    .hasMessageContaining("passed");
        }
    }
}
