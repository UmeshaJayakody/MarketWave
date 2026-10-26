package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.marketwave.rental.domain.RentalVehicleTest.NOW;
import static com.marketwave.rental.domain.RentalVehicleTest.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripPlannerTest {

    /** Colombo Fort, Kandy and Nuwara Eliya. */
    static final double[] COLOMBO = {6.9344, 79.8428};
    static final double[] KANDY = {7.2906, 80.6337};
    static final double[] NUWARA_ELIYA = {6.9497, 80.7891};

    static final LocalDate FIRST = TODAY.plusDays(10);

    static CrewMember crew(Host host, CrewRole role) {
        boolean driver = role == CrewRole.DRIVER;
        return new CrewMember(host.getId(), new CrewMember.Profile(role, driver ? "Sunil Perera" : "Ruwan Silva", null,
                driver ? 22 : 9, driver ? 15 : null, driver ? "D1" : null, driver ? 12 : null, !driver, "Sinhala, English",
                "Hill country, the south", null));
    }

    static TripBus.Profile bus(CrewMember driver, CrewMember conductor) {
        return new TripBus.Profile("Hill Rider luxury coach", "Mitsubishi", "Rosa", 2019, 29, "2x2",
                Set.of(Amenity.AIR_CONDITIONING, Amenity.RECLINING_SEATS), List.of(), "Kept spotless.", "Full cover",
                "NTC route permit", TODAY.minusDays(20), "Kandy", KANDY[0], KANDY[1], new BigDecimal("180"), 100,
                new BigDecimal("6000"), "The operator arranges the crew's rooms", driver.getId(), conductor.getId());
    }

    static Trip.Plan plan(int groupSize, LocalDate startsOn, LocalDate endsOn, List<Trip.Stop> stops) {
        return new Trip.Plan("Office trip to the hills", TripPurpose.STAFF, groupSize, startsOn, endsOn, "Colombo Fort",
                COLOMBO[0], COLOMBO[1], null, stops);
    }

    static List<Trip.Stop> hills() {
        return List.of(
                new Trip.Stop(FIRST.plusDays(1), 540, "Nuwara Eliya", NUWARA_ELIYA[0], NUWARA_ELIYA[1], "Gregory Lake", true),
                new Trip.Stop(FIRST, 600, "Kandy", KANDY[0], KANDY[1], "Temple of the Tooth", true),
                new Trip.Stop(FIRST, null, "Lunch on the way", null, null, null, false));
    }

    /** The problems a validation lists. */
    static List<String> violations(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        Throwable error = org.assertj.core.api.Assertions.catchThrowable(call);
        assertThat(error).isInstanceOf(BadRequestException.class);
        return ((List<?>) ((BadRequestException) error).details().get("violations")).stream().map(Object::toString).toList();
    }

    @Nested
    class Trips {

        @Test
        void theScheduleIsSortedByDayAndTimeWithUntimedStopsFirst() {
            Trip trip = new Trip(UUID.randomUUID(), "Nimal", plan(25, FIRST, FIRST.plusDays(2), hills()), TODAY);
            assertThat(trip.getStops()).extracting(TripStop::getPlace)
                    .containsExactly("Lunch on the way", "Kandy", "Nuwara Eliya");
            assertThat(trip.days()).isEqualTo(3);
        }

        @Test
        void theDistanceRunsFromThePickupThroughTheStopsAndBack() {
            Trip trip = new Trip(UUID.randomUUID(), "Nimal", plan(25, FIRST, FIRST.plusDays(2), hills()), TODAY);
            double straight = Trip.haversineKm(COLOMBO[0], COLOMBO[1], KANDY[0], KANDY[1])
                    + Trip.haversineKm(KANDY[0], KANDY[1], NUWARA_ELIYA[0], NUWARA_ELIYA[1])
                    + Trip.haversineKm(NUWARA_ELIYA[0], NUWARA_ELIYA[1], COLOMBO[0], COLOMBO[1]);
            assertThat(trip.getDistanceKm()).isEqualTo((int) Math.round(straight * Trip.ROAD_FACTOR));
            // Colombo to Kandy is about 95 km in a straight line: the whole loop is a few hundred.
            assertThat(trip.getDistanceKm()).isBetween(300, 450);
        }

        @Test
        void anInvalidPlanListsEveryProblem() {
            Trip.Plan bad = new Trip.Plan("x", null, 0, TODAY.minusDays(1), TODAY.minusDays(3), "", 0, 0, null,
                    List.of(new Trip.Stop(TODAY.plusDays(40), 1500, "", 51.5, null, null, false)));
            assertThat(violations(() -> new Trip(UUID.randomUUID(), "Nimal", bad, TODAY))).hasSize(11)
                    .anyMatch(v -> v.startsWith("title")).anyMatch(v -> v.startsWith("pickup:"))
                    .anyMatch(v -> v.startsWith("stops[0].minute")).anyMatch(v -> v.startsWith("stops[0]: a place in Sri Lanka"));
        }

        @Test
        void aTripIsAtMostThirtyDays() {
            assertThatThrownBy(() -> new Trip(UUID.randomUUID(), "Nimal", plan(10, FIRST, FIRST.plusDays(Trip.MAX_DAYS), List.of()),
                    TODAY)).isInstanceOf(BadRequestException.class).hasMessageContaining("at most 30 days");
        }

        @Test
        void onceABusIsConfirmedTheDaysAndAGrowingGroupAreFixedButTheScheduleCanChange() {
            Trip trip = new Trip(UUID.randomUUID(), "Nimal", plan(25, FIRST, FIRST.plusDays(2), hills()), TODAY);
            assertThatThrownBy(() -> trip.update(plan(25, FIRST.plusDays(1), FIRST.plusDays(3), List.of()), TODAY, true))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("confirmed");
            assertThatThrownBy(() -> trip.update(plan(30, FIRST, FIRST.plusDays(2), List.of()), TODAY, true))
                    .isInstanceOf(BusinessRuleException.class);

            trip.update(plan(20, FIRST, FIRST.plusDays(2), List.of()), TODAY, true);
            assertThat(trip.getGroupSize()).isEqualTo(20);
            assertThat(trip.getStops()).isEmpty();
            // No stops with a point: the bus goes nowhere measurable.
            assertThat(trip.getDistanceKm()).isZero();
        }

        @Test
        void aCancelledTripCantChange() {
            Trip trip = new Trip(UUID.randomUUID(), "Nimal", plan(25, FIRST, FIRST.plusDays(2), hills()), TODAY);
            trip.cancel();
            assertThatThrownBy(() -> trip.update(plan(25, FIRST, FIRST.plusDays(2), hills()), TODAY, false))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("cancelled");
        }
    }

    @Nested
    class Buses {

        @Test
        void aBusNeedsTheOperatorsOwnDriverAndConductorInTheirRoles() {
            Host host = RentalVehicleTest.host();
            CrewMember driver = crew(host, CrewRole.DRIVER);
            CrewMember conductor = crew(host, CrewRole.CONDUCTOR);
            CrewMember stranger = crew(RentalVehicleTest.host(), CrewRole.DRIVER);

            assertThatThrownBy(() -> new TripBus(host, "hill-rider", bus(conductor, driver), conductor, driver, NOW))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("drivers");
            assertThatThrownBy(() -> new TripBus(host, "hill-rider", bus(stranger, conductor), stranger, conductor, NOW))
                    .isInstanceOf(BusinessRuleException.class);

            TripBus bus = new TripBus(host, "hill-rider", bus(driver, conductor), driver, conductor, NOW);
            assertThat(bus.getStatus()).isEqualTo(VehicleStatus.PENDING);
            assertThat(bus.isVisible()).isFalse();
            assertThat(bus.getAmenities()).contains(Amenity.AIR_CONDITIONING);
        }

        @Test
        void aDriverSaysHowManyYearsOnBusesAndTheirLicence() {
            Host host = RentalVehicleTest.host();
            assertThat(violations(() -> new CrewMember(host.getId(), new CrewMember.Profile(CrewRole.DRIVER, "Sunil", null, 5, 9,
                    null, null, false, "Sinhala", null, null))))
                    .anyMatch(v -> v.startsWith("busYears")).anyMatch(v -> v.startsWith("licenceClass"));
            // A conductor needs neither.
            new CrewMember(host.getId(), new CrewMember.Profile(CrewRole.CONDUCTOR, "Ruwan", null, 3, null, null, null, true,
                    "Sinhala", null, null));
        }

        @ParameterizedTest(name = "{0} days, {1} km: Rs {2}")
        @CsvSource({
                "3, 400, 90000",    // 400 km at Rs 180 plus three days' allowance
                "3, 120, 72000",    // a short trip still pays the 100 km a day minimum
                "1, 0, 24000"})
        void theSuggestedPriceIsTheKilometresAtLeastTheDailyMinimumPlusTheCrewsAllowance(int days, int km, int price) {
            Host host = RentalVehicleTest.host();
            CrewMember driver = crew(host, CrewRole.DRIVER);
            CrewMember conductor = crew(host, CrewRole.CONDUCTOR);
            TripBus bus = new TripBus(host, "hill-rider", bus(driver, conductor), driver, conductor, NOW);
            assertThat(bus.suggestedPrice(days, km)).isEqualByComparingTo(String.valueOf(price));
        }

        @Test
        void aBusIsApprovedOncePausedByItsOperatorAndPutBackAfterATakedown() {
            Host host = RentalVehicleTest.host();
            CrewMember driver = crew(host, CrewRole.DRIVER);
            CrewMember conductor = crew(host, CrewRole.CONDUCTOR);
            TripBus bus = new TripBus(host, "hill-rider", bus(driver, conductor), driver, conductor, NOW);
            bus.approve(NOW);
            bus.pause();
            assertThat(bus.isVisible()).isFalse();
            bus.resume();
            bus.suspend("Expired route permit");
            assertThatThrownBy(bus::resume).isInstanceOf(BusinessRuleException.class);
            bus.reinstate();
            assertThat(bus.isVisible()).isTrue();
            assertThat(bus.getStatusReason()).isNull();
        }
    }

    @Nested
    class Requests {

        private TripRequest request() {
            Host host = RentalVehicleTest.host();
            CrewMember driver = crew(host, CrewRole.DRIVER);
            CrewMember conductor = crew(host, CrewRole.CONDUCTOR);
            TripBus bus = new TripBus(host, "hill-rider", bus(driver, conductor), driver, conductor, NOW);
            Trip trip = new Trip(UUID.randomUUID(), "Nimal", plan(25, FIRST, FIRST.plusDays(2), hills()), TODAY);
            return new TripRequest(trip, bus, " 077 765 4321 ", "Office trip", "key-12345678");
        }

        @Test
        void quotedThenConfirmedThenCompletedOnceTheTripStarts() {
            TripRequest request = request();
            assertThatThrownBy(() -> request.confirm(NOW)).isInstanceOf(BusinessRuleException.class);
            request.quote(new BigDecimal("95000"), "Fuel, tolls and the crew's rooms", "Happy to take you", NOW);
            request.quote(new BigDecimal("92000"), null, null, NOW);
            assertThat(request.getQuoteAmount()).isEqualByComparingTo("92000");
            request.confirm(NOW);
            assertThatThrownBy(() -> request.complete(FIRST.minusDays(1))).isInstanceOf(BusinessRuleException.class);
            assertThat(request.isReviewableOn(FIRST.plusDays(2))).isFalse();
            assertThat(request.isReviewableOn(FIRST.plusDays(3))).isTrue();
            request.complete(FIRST);
            assertThat(request.getStatus()).isEqualTo(TripRequest.Status.COMPLETED);
        }

        @Test
        void aQuoteIsForTheWholeTripAndMoreThanNothing() {
            TripRequest request = request();
            assertThatThrownBy(() -> request.quote(BigDecimal.ZERO, null, null, NOW))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("whole trip");
        }

        @Test
        void aConfirmedBusIsWithdrawnOnlyBeforeTheTripStarts() {
            TripRequest request = request();
            request.quote(new BigDecimal("92000"), null, null, NOW);
            request.confirm(NOW);
            assertThatThrownBy(() -> request.withdraw(FIRST)).isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("started");
            request.withdraw(FIRST.minusDays(1));
            assertThat(request.getStatus()).isEqualTo(TripRequest.Status.WITHDRAWN);
            assertThatThrownBy(() -> request.decline(null)).isInstanceOf(BusinessRuleException.class);
        }

        @Test
        void theRequestKeepsTheTripsDaysGroupAndDistance() {
            TripRequest request = request();
            assertThat(request.getPhone()).isEqualTo("077 765 4321");
            assertThat(request.getGroupSize()).isEqualTo(25);
            assertThat(request.overlaps(FIRST.plusDays(2), FIRST.plusDays(5))).isTrue();
            assertThat(request.overlaps(FIRST.plusDays(3), FIRST.plusDays(5))).isFalse();
        }
    }
}
