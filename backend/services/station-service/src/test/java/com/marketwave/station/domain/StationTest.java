package com.marketwave.station.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StationTest {

    /** Tuesday 2026-10-27, 09:15 in Colombo. */
    static final Instant NOW = LocalDate.of(2026, 10, 27).atTime(9, 15).atZone(Station.ZONE).toInstant();

    static StationProfile profile(Set<StationType> types, List<StationProfile.ChargerSpec> chargers) {
        return new StationProfile("Lanka Auto Care", "Full service and detailing since 1998.", types, "081 222 3333",
                "077 123 4567", "No. 12, Peradeniya Road", "Kandy", 7.2906, 80.6337, null, null, List.of(),
                List.of(new StationProfile.Service(null, "Full service", "Oil, filters and a 40-point check",
                        new BigDecimal("12500"), 90), new StationProfile.Service(null, "Body wash", null, null, 30)),
                chargers,
                List.of(new StationProfile.Hours(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(17, 0)),
                        new StationProfile.Hours(DayOfWeek.WEDNESDAY, LocalTime.of(8, 0), LocalTime.of(17, 0))),
                2, true, 60);
    }

    static StationProfile profile() {
        return profile(Set.of(StationType.SERVICE, StationType.WASH), List.of());
    }

    static Station approved() {
        Station station = Station.create(UUID.randomUUID(), "lanka-auto-care-kandy", profile(), NOW);
        station.approve(NOW);
        return station;
    }

    @Nested
    class Profile {

        @Test
        void aValidStationIsWaitingForAnAdmin() {
            Station station = Station.create(UUID.randomUUID(), "lanka-auto-care-kandy", profile(), NOW);

            assertThat(station.getStatus()).isEqualTo(StationStatus.PENDING);
            assertThat(station.getSlug()).startsWith("lanka-auto-care-kandy-").hasSize("lanka-auto-care-kandy-".length() + 6);
            assertThat(station.getServices()).extracting(ServiceItem::getName).containsExactly("Full service", "Body wash");
            assertThat(station.getServices()).allSatisfy(service -> assertThat(service.getKey()).hasSize(8));
            assertThat(station.isVisible()).isFalse();
        }

        @Test
        void everyProblemIsListedAtOnce() {
            StationProfile bad = new StationProfile("A", null, Set.of(), "123", null, "", "Kandy", 51.5, -0.1, "javascript:x",
                    null, List.of(), List.of(), List.of(), List.of(), 0, true, 45);

            assertThatThrownBy(bad::validated).isInstanceOf(BadRequestException.class)
                    .satisfies(error -> assertThat(((BadRequestException) error).details().get("violations"))
                            .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                            .anyMatch(v -> v.toString().startsWith("name"))
                            .anyMatch(v -> v.toString().startsWith("types"))
                            .anyMatch(v -> v.toString().startsWith("phone"))
                            .anyMatch(v -> v.toString().startsWith("location"))
                            .anyMatch(v -> v.toString().startsWith("logoUrl"))
                            .anyMatch(v -> v.toString().startsWith("bays"))
                            .anyMatch(v -> v.toString().startsWith("slotMinutes")));
        }

        @Test
        void aChargingStationListsItsChargersAndOthersDropThem() {
            assertThatThrownBy(() -> profile(Set.of(StationType.CHARGING), List.of()).validated())
                    .hasMessageContaining("chargers");

            List<StationProfile.ChargerSpec> chargers = List.of(new StationProfile.ChargerSpec(Connector.CCS2, new BigDecimal("60"), 2));
            Station station = Station.create(UUID.randomUUID(), "x", profile(Set.of(StationType.CHARGING), chargers), NOW);
            assertThat(station.getChargers()).extracting(Charger::getConnector).containsExactly(Connector.CCS2);

            station.update(profile(Set.of(StationType.WASH), chargers));
            assertThat(station.getChargers()).isEmpty();
        }

        @Test
        void editsKeepAServicesKeySoBookingsStillPointAtIt() {
            Station station = approved();
            String key = station.getServices().getFirst().getKey();

            StationProfile renamed = profile();
            List<StationProfile.Service> services = List.of(new StationProfile.Service(key, "Full service (petrol)", null,
                    new BigDecimal("13000"), 90), new StationProfile.Service("not-ours", "Polish", null, null, 60));
            station.update(new StationProfile(renamed.name(), renamed.description(), renamed.types(), renamed.phone(),
                    renamed.whatsapp(), renamed.address(), renamed.city(), renamed.latitude(), renamed.longitude(), null, null,
                    List.of(), services, List.of(), renamed.hours(), 2, true, 60));

            assertThat(station.service(key)).get().extracting(ServiceItem::getName).isEqualTo("Full service (petrol)");
            assertThat(station.getServices().get(1).getKey()).isNotEqualTo("not-ours");
            assertThat(station.getStatus()).isEqualTo(StationStatus.APPROVED);
        }
    }

    @Nested
    class Moderation {

        @Test
        void anAdminApprovesOrTurnsDownAndTheOwnerSendsItAgain() {
            Station station = Station.create(UUID.randomUUID(), "x", profile(), NOW);

            station.reject("The pin is in the sea");
            assertThat(station.getStatus()).isEqualTo(StationStatus.REJECTED);
            assertThat(station.getStatusReason()).isEqualTo("The pin is in the sea");
            assertThatThrownBy(() -> station.approve(NOW)).isInstanceOf(BusinessRuleException.class);

            station.resubmit(NOW);
            station.approve(NOW);
            assertThat(station.isVisible()).isTrue();
            assertThat(station.getStatusReason()).isNull();

            station.suspend("Reported as closed");
            assertThat(station.isVisible()).isFalse();
            station.reinstate();
            assertThat(station.isVisible()).isTrue();
        }

        @Test
        void turningDownNeedsAReason() {
            Station station = Station.create(UUID.randomUUID(), "x", profile(), NOW);
            assertThatThrownBy(() -> station.reject(" ")).hasFieldOrPropertyWithValue("code", "REASON_REQUIRED");
        }
    }

    @Nested
    class Times {

        @Test
        void openNowFollowsTheHoursInSriLankaTime() {
            Station station = approved();

            assertThat(station.isOpenAt(NOW)).isTrue();
            assertThat(station.isOpenAt(LocalDate.of(2026, 10, 27).atTime(17, 0).atZone(Station.ZONE).toInstant())).isFalse();
            // Monday: no hours.
            assertThat(station.isOpenAt(LocalDate.of(2026, 10, 26).atTime(10, 0).atZone(Station.ZONE).toInstant())).isFalse();
        }

        @Test
        void slotsRunFromOpeningToClosingAndOnlyAhead() {
            Station station = approved();

            List<Instant> today = station.slotsOn(LocalDate.of(2026, 10, 27), NOW);
            // 08:00 and 09:00 have passed; the last one-hour slot starts at 16:00.
            assertThat(today).hasSize(7);
            assertThat(today.getFirst()).isEqualTo(LocalDate.of(2026, 10, 27).atTime(10, 0).atZone(Station.ZONE).toInstant());
            assertThat(today.getLast()).isEqualTo(LocalDate.of(2026, 10, 27).atTime(16, 0).atZone(Station.ZONE).toInstant());
            assertThat(station.slotsOn(LocalDate.of(2026, 10, 26), NOW)).isEmpty();
            assertThat(station.slotsOn(LocalDate.of(2026, 10, 26).minusDays(1), NOW)).isEmpty();
            assertThat(station.slotsOn(LocalDate.of(2026, 10, 27).plusDays(Station.BOOKING_DAYS + 7), NOW)).isEmpty();
        }

        @Test
        void bookingsTakeOnlyTheStationsOwnTimes() {
            Station station = approved();
            Instant ten = LocalDate.of(2026, 10, 27).atTime(10, 0).atZone(Station.ZONE).toInstant();

            assertThat(station.takesBookingAt(ten, NOW)).isTrue();
            assertThat(station.takesBookingAt(ten.plusSeconds(600), NOW)).isFalse();
            Station pending = Station.create(UUID.randomUUID(), "x", profile(), NOW);
            assertThat(pending.takesBookingAt(ten, NOW)).isFalse();
        }
    }

    @Test
    void theRatingIsRoundedAndEmptyWithoutReviews() {
        Station station = approved();
        station.rated(4.3333, 3);
        assertThat(station.getRatingAverage()).isEqualByComparingTo("4.33");
        station.rated(0, 0);
        assertThat(station.getRatingAverage()).isNull();
    }
}
