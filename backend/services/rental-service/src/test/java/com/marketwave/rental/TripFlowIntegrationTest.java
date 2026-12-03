package com.marketwave.rental;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.rental.domain.RentalVehicle;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The trip planner against real Postgres with PostGIS: an operator lists a bus with its crew, an
 * admin approves it, a traveller plans a private trip, asks buses, and confirms one quote; a bus
 * never takes two trips on one day, and a trip never gets two buses.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class TripFlowIntegrationTest {

    private static final double[] KANDY = {7.2906, 80.6337};
    private static final double[] COLOMBO = {6.9344, 79.8428};
    private static final double[] NUWARA_ELIYA = {6.9497, 80.7891};

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID operator = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private final UUID nimal = UUID.randomUUID();
    private final UUID shanika = UUID.randomUUID();
    private final LocalDate today = LocalDate.now(RentalVehicle.ZONE);
    /** A word only this test's buses have, so searches see only them. */
    private final String tag = "t" + UUID.randomUUID().toString().substring(0, 8);

    private static RequestPostProcessor user(UUID id, String name, String... roles) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                        .claim("roles", List.of(roles)).claim("email_verified", true))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private static RequestPostProcessor traveller(UUID id) {
        return user(id, "Traveller " + id.toString().substring(0, 4), "BUYER");
    }

    private RequestPostProcessor operatorUser() {
        return user(operator, "Kamal", "BUYER");
    }

    private RequestPostProcessor staff() {
        return user(admin, "Admin", "ADMIN");
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode created(ResultActions result) throws Exception {
        var response = result.andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
        return json.readTree(response.getContentAsString());
    }

    private String operatorWithCrew() throws Exception {
        send(put("/api/v1/rentals/host").with(operatorUser()), """
                {"name":"Hill Country Tours %s","kind":"BUSINESS","about":"Tours since 2005.","phone":"081 222 3333",
                 "city":"Kandy","latitude":%s,"longitude":%s}""".formatted(tag, KANDY[0], KANDY[1]))
                .andExpect(status().isOk());
        return crew("DRIVER", "Sunil Perera") + "," + crew("CONDUCTOR", "Ruwan Silva");
    }

    private String crew(String role, String name) throws Exception {
        boolean driver = role.equals("DRIVER");
        return created(send(post("/api/v1/rentals/crew").with(operatorUser()), """
                {"role":"%s","name":"%s","yearsExperience":%d,"busYears":%s,"licenceClass":%s,"accidentFreeYears":%s,
                 "firstAidTrained":%s,"languages":"Sinhala, English","regions":"Hill country"}"""
                .formatted(role, name, driver ? 22 : 9, driver ? "15" : "null", driver ? "\"D1\"" : "null",
                        driver ? "12" : "null", !driver))).get("id").asString();
    }

    private static String bus(String name, int seats, String amenities, String crew) {
        String[] ids = crew.split(",");
        return """
                {"name":"%s","make":"Mitsubishi","model":"Rosa","year":2019,"seats":%d,"layout":"2x2","amenities":[%s],
                 "photos":[],"description":"Kept spotless.","insurance":"Full cover","routePermit":"NTC permit",
                 "city":"Kandy","latitude":%s,"longitude":%s,"perKmRate":180,"minKmPerDay":100,"crewAllowance":6000,
                 "driverId":"%s","conductorId":"%s"}""".formatted(name, seats, amenities, KANDY[0], KANDY[1], ids[0], ids[1]);
    }

    private JsonNode approvedBus(String name, int seats, String crew) throws Exception {
        JsonNode bus = created(send(post("/api/v1/rentals/trip-buses").with(operatorUser()),
                bus(name + " " + tag, seats, "\"AIR_CONDITIONING\",\"RECLINING_SEATS\"", crew)));
        mvc.perform(post("/api/v1/rentals/admin/trip-buses/" + bus.get("id").asString() + "/approve").with(staff()))
                .andExpect(status().isOk());
        return bus;
    }

    private static String trip(int group, LocalDate from, LocalDate to, Long version) {
        return """
                {"title":"Office trip to the hills","purpose":"STAFF","groupSize":%d,"startsOn":"%s","endsOn":"%s",
                 "pickupPlace":"Colombo Fort","pickupLatitude":%s,"pickupLongitude":%s,"notes":"Two elders in the group",
                 "stops":[{"day":"%s","minute":600,"place":"Kandy","latitude":%s,"longitude":%s,"note":"Temple","overnight":true},
                          {"day":"%s","place":"Nuwara Eliya","latitude":%s,"longitude":%s,"overnight":false}],
                 "version":%s}""".formatted(group, from, to, COLOMBO[0], COLOMBO[1], from, KANDY[0], KANDY[1], to,
                NUWARA_ELIYA[0], NUWARA_ELIYA[1], version);
    }

    private JsonNode planned(UUID who, int group, LocalDate from, LocalDate to) throws Exception {
        return created(send(post("/api/v1/rentals/trips").with(traveller(who)), trip(group, from, to, null)));
    }

    private ResultActions ask(UUID who, String tripId, String busId, String key) throws Exception {
        return send(post("/api/v1/rentals/trips/" + tripId + "/requests").param("busId", busId).with(traveller(who))
                .header("Idempotency-Key", key), "{\"phone\":\"077 765 4321\",\"message\":\"Office trip\"}");
    }

    private String asked(UUID who, String tripId, String busId) throws Exception {
        return created(ask(who, tripId, busId, "key-" + UUID.randomUUID())).get("id").asString();
    }

    private void quoted(String requestId, int amount) throws Exception {
        send(post("/api/v1/rentals/trip-requests/" + requestId + "/quote").with(operatorUser()),
                "{\"amount\":%d,\"note\":\"Fuel, tolls and the crew's rooms\",\"message\":\"Happy to take you\"}".formatted(amount))
                .andExpect(jsonPath("$.status").value("QUOTED"));
    }

    private List<String> slugs(ResultActions result) throws Exception {
        List<String> slugs = new ArrayList<>();
        body(result).get("items").forEach(item -> slugs.add(item.get("slug").asString()));
        return slugs;
    }

    private List<String> events(String busId) {
        return jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", busId).query(String.class).list();
    }

    @Test
    void anOperatorListsABusWithItsCrewAndItShowsOnceApproved() throws Exception {
        // Before the rental profile there's no crew, and nothing to add it to.
        mvc.perform(get("/api/v1/rentals/crew").with(operatorUser())).andExpect(jsonPath("$.length()").value(0));
        send(post("/api/v1/rentals/crew").with(operatorUser()), "{\"role\":\"DRIVER\",\"name\":\"Sunil\"}")
                .andExpect(jsonPath("$.code").value("PROFILE_REQUIRED"));
        String crew = operatorWithCrew();
        String[] ids = crew.split(",");
        mvc.perform(get("/api/v1/rentals/crew").with(operatorUser())).andExpect(jsonPath("$.length()").value(2));

        // The conductor can't drive it, and someone else's crew can't be on it.
        send(post("/api/v1/rentals/trip-buses").with(operatorUser()), bus("Swapped " + tag, 29, "", ids[1] + "," + ids[0]))
                .andExpect(jsonPath("$.code").value("INVALID_CREW"));
        send(post("/api/v1/rentals/trip-buses").with(traveller(nimal)), bus("Not mine " + tag, 29, "", crew))
                .andExpect(jsonPath("$.code").value("PROFILE_REQUIRED"));

        JsonNode bus = created(send(post("/api/v1/rentals/trip-buses").with(operatorUser()),
                bus("Hill Rider " + tag, 29, "\"AIR_CONDITIONING\",\"RECLINING_SEATS\"", crew)));
        String slug = bus.get("slug").asString();
        assertThat(bus.get("status").asString()).isEqualTo("PENDING");

        // Waiting for an admin: only the operator sees it.
        mvc.perform(get("/api/v1/rentals/trip-buses/" + slug)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/rentals/trip-buses/" + slug).with(operatorUser())).andExpect(status().isOk());
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag)))).isEmpty();
        assertThat(body(mvc.perform(get("/api/v1/rentals/admin/trip-buses/pending").with(staff()))).toString())
                .contains(slug, "Sunil Perera", "Ruwan Silva");
        mvc.perform(get("/api/v1/rentals/admin/trip-buses/pending").with(operatorUser())).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/rentals/admin/trip-buses/" + bus.get("id").asString() + "/approve").with(staff()))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Approved: counted, in the search, with its crew on its page and on the operator's page.
        JsonNode stats = body(mvc.perform(get("/api/v1/rentals/trip-buses/stats")));
        assertThat(stats.get("buses").asLong()).isPositive();
        assertThat(stats.get("seats").asLong()).isGreaterThanOrEqualTo(29);
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag)))).containsExactly(slug);
        mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag).param("lat", String.valueOf(COLOMBO[0]))
                        .param("lng", String.valueOf(COLOMBO[1])).param("radiusKm", "150"))
                .andExpect(jsonPath("$.items[0].driverName").value("Sunil Perera"))
                .andExpect(jsonPath("$.items[0].driverYears").value(22))
                .andExpect(jsonPath("$.items[0].amenities.length()").value(2));
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag).param("lat", String.valueOf(COLOMBO[0]))
                .param("lng", String.valueOf(COLOMBO[1])).param("radiusKm", "50")))).isEmpty();
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag).param("seats", "40")))).isEmpty();
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag)
                .param("amenities", "AIR_CONDITIONING", "WIFI")))).isEmpty();
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag)
                .param("amenities", "AIR_CONDITIONING")))).containsExactly(slug);
        mvc.perform(get("/api/v1/rentals/trip-buses/" + slug))
                .andExpect(jsonPath("$.driver.licenceClass").value("D1"))
                .andExpect(jsonPath("$.driver.accidentFreeYears").value(12))
                .andExpect(jsonPath("$.conductor.firstAidTrained").value(true))
                .andExpect(jsonPath("$.operator.name").value("Hill Country Tours " + tag));
        String hostSlug = body(mvc.perform(get("/api/v1/rentals/host").with(operatorUser()))).get("slug").asString();
        mvc.perform(get("/api/v1/rentals/owners/" + hostSlug))
                .andExpect(jsonPath("$.vehicles.length()").value(0))
                .andExpect(jsonPath("$.buses[0].slug").value(slug));

        // The driver is on a bus: they stay until the bus has another.
        mvc.perform(delete("/api/v1/rentals/crew/" + ids[0]).with(operatorUser()))
                .andExpect(jsonPath("$.code").value("CREW_ON_BUS"));
        assertThat(events(bus.get("id").asString())).contains("TripBusApproved");
    }

    @Test
    void aTravellerAsksTwoBusesAndConfirmsOneQuote() throws Exception {
        String crew = operatorWithCrew();
        JsonNode first = approvedBus("Hill Rider", 29, crew);
        JsonNode second = approvedBus("Lake Coach", 33, crew);
        String a = first.get("id").asString();
        String b = second.get("id").asString();
        LocalDate from = today.plusDays(30);

        JsonNode trip = planned(nimal, 25, from, from.plusDays(2));
        String tripId = trip.get("id").asString();
        assertThat(trip.get("distanceKm").asInt()).isBetween(300, 450);
        assertThat(trip.get("stops").get(0).get("time").asString()).isEqualTo("10:00");
        // A trip is private to its traveller.
        mvc.perform(get("/api/v1/rentals/trips/" + tripId).with(traveller(shanika))).andExpect(status().isNotFound());
        ask(shanika, tripId, a, "key-" + UUID.randomUUID()).andExpect(status().isNotFound());

        ask(nimal, tripId, a, "key-nimal-first").andExpect(status().isCreated());
        ask(nimal, tripId, a, "key-nimal-first").andExpect(status().isOk());
        ask(nimal, tripId, a, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("REQUEST_EXISTS"));
        String toB = asked(nimal, tripId, b);
        String big = planned(nimal, 40, from, from.plusDays(2)).get("id").asString();
        ask(nimal, big, a, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("TOO_FEW_SEATS"));

        // The operator sees both, each with the trip's schedule and a suggested price.
        JsonNode inbox = body(mvc.perform(get("/api/v1/rentals/trip-requests").with(operatorUser())));
        assertThat(inbox).hasSize(2);
        String toA = body(mvc.perform(get("/api/v1/rentals/trips/" + tripId).with(traveller(nimal))))
                .get("requests").get(0).get("id").asString();
        mvc.perform(get("/api/v1/rentals/trip-requests/" + toA).with(operatorUser()))
                .andExpect(jsonPath("$.trip.stops[1].place").value("Nuwara Eliya"))
                .andExpect(jsonPath("$.request.travellerPhone").value("077 765 4321"))
                .andExpect(jsonPath("$.request.suggestedPrice").isNumber());
        mvc.perform(get("/api/v1/rentals/trip-requests/" + toA).with(traveller(shanika))).andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/rentals/trip-requests/" + toA + "/confirm").with(traveller(nimal)))
                .andExpect(jsonPath("$.code").value("REQUEST_CLOSED"));
        quoted(toA, 95000);
        quoted(toB, 99000);
        mvc.perform(get("/api/v1/rentals/trips").with(traveller(nimal)))
                .andExpect(jsonPath("$[?(@.id == '" + tripId + "')].busStatus").value("QUOTED"))
                .andExpect(jsonPath("$[?(@.id == '" + tripId + "')].quotes").value(2));

        // Confirming one quote books the bus and withdraws the other.
        mvc.perform(post("/api/v1/rentals/trip-requests/" + toA + "/confirm").with(traveller(nimal)))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.quoteAmount").value(95000));
        mvc.perform(get("/api/v1/rentals/trips/" + tripId).with(traveller(nimal)))
                .andExpect(jsonPath("$.requests[1].status").value("WITHDRAWN"));
        mvc.perform(get("/api/v1/rentals/trips").with(traveller(nimal)))
                .andExpect(jsonPath("$[?(@.id == '" + tripId + "')].busStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$[?(@.id == '" + tripId + "')].confirmedBus").value("Hill Rider " + tag));
        ask(nimal, tripId, b, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("TRIP_BOOKED"));

        // The bus's calendar fills, and the search leaves it out for those days.
        assertThat(body(mvc.perform(get("/api/v1/rentals/trip-buses/" + a + "/busy")
                .param("from", today.toString()).param("to", today.plusDays(90).toString())))).hasSize(1);
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/trip-buses").param("q", tag)
                .param("from", from.plusDays(1).toString()).param("to", from.plusDays(5).toString()))))
                .containsExactly(second.get("slug").asString());

        // The days are fixed now; the schedule within them isn't.
        send(put("/api/v1/rentals/trips/" + tripId).with(traveller(nimal)), trip(25, from.plusDays(1), from.plusDays(3), 0L))
                .andExpect(jsonPath("$.code").value("TRIP_BOOKED"));
        JsonNode edited = body(send(put("/api/v1/rentals/trips/" + tripId).with(traveller(nimal)),
                trip(20, from, from.plusDays(2), trip.get("version").asLong())));
        assertThat(edited.get("groupSize").asInt()).isEqualTo(20);
        assertThat(edited.get("version").asLong()).isGreaterThan(trip.get("version").asLong());
        send(put("/api/v1/rentals/trips/" + tripId).with(traveller(nimal)), trip(20, from, from.plusDays(2), trip.get("version").asLong()))
                .andExpect(jsonPath("$.code").value("TRIP_CHANGED"));

        assertThat(events(a)).contains("TripRequested", "TripQuoted", "TripConfirmed");
        assertThat(events(b)).contains("TripRequested", "TripQuoted", "TripWithdrawn");
    }

    @Test
    void aBusNeverTakesTwoTripsOnOneDayAndATripNeverGetsTwoBuses() throws Exception {
        String crew = operatorWithCrew();
        String a = approvedBus("Hill Rider", 29, crew).get("id").asString();
        LocalDate from = today.plusDays(50);

        // Five travellers' trips overlap; the operator quotes them all and all five confirm at once.
        List<String> requests = new ArrayList<>();
        List<UUID> travellers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            UUID who = UUID.randomUUID();
            String trip = planned(who, 20, from.plusDays(i % 3), from.plusDays(2 + i % 3)).get("id").asString();
            String request = asked(who, trip, a);
            quoted(request, 90000 + i);
            requests.add(request);
            travellers.add(who);
        }
        assertThat(confirmedAtOnce(requests, travellers)).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM trip_requests WHERE bus_id = :bus AND status = 'CONFIRMED'")
                .param("bus", UUID.fromString(a)).query(Integer.class).single()).isEqualTo(1);

        // One trip, two quotes from two buses, both confirmed at once: one bus gets it.
        String b = approvedBus("Lake Coach", 33, crew).get("id").asString();
        String c = approvedBus("Peak Cruiser", 35, crew).get("id").asString();
        String trip = planned(nimal, 25, from.plusDays(20), from.plusDays(21)).get("id").asString();
        String toB = asked(nimal, trip, b);
        String toC = asked(nimal, trip, c);
        quoted(toB, 70000);
        quoted(toC, 72000);
        assertThat(confirmedAtOnce(List.of(toB, toC), List.of(nimal, nimal))).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM trip_requests WHERE trip_id = :trip AND status = 'CONFIRMED'")
                .param("trip", UUID.fromString(trip)).query(Integer.class).single()).isEqualTo(1);
    }

    private int confirmedAtOnce(List<String> requests, List<UUID> travellers) throws Exception {
        List<Callable<Integer>> confirms = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            String request = requests.get(i);
            UUID who = travellers.get(i);
            confirms.add(() -> mvc.perform(post("/api/v1/rentals/trip-requests/" + request + "/confirm").with(traveller(who)))
                    .andReturn().getResponse().getStatus());
        }
        int confirmed = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> result : pool.invokeAll(confirms)) {
                confirmed += result.get() == 200 ? 1 : 0;
            }
        }
        return confirmed;
    }

    @Test
    void aTripIsReviewedOnceItIsOverAndACancelledTripFreesTheBus() throws Exception {
        String crew = operatorWithCrew();
        JsonNode bus = approvedBus("Hill Rider", 29, crew);
        String id = bus.get("id").asString();
        String slug = bus.get("slug").asString();

        String trip = planned(nimal, 20, today, today).get("id").asString();
        String request = asked(nimal, trip, id);
        quoted(request, 30000);
        mvc.perform(post("/api/v1/rentals/trip-requests/" + request + "/confirm").with(traveller(nimal)))
                .andExpect(status().isOk());

        send(put("/api/v1/rentals/trip-requests/" + request + "/review").with(traveller(nimal)), "{\"rating\":5}")
                .andExpect(jsonPath("$.code").value("NOT_YET"));
        mvc.perform(post("/api/v1/rentals/trip-requests/" + request + "/complete").with(operatorUser()))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/v1/rentals/trips/" + trip).with(traveller(nimal)))
                .andExpect(jsonPath("$.requests[0].reviewable").value(true));
        String review = body(send(put("/api/v1/rentals/trip-requests/" + request + "/review").with(traveller(nimal)),
                "{\"rating\":4,\"comment\":\"Sunil drove carefully\"}")).get("id").asString();
        send(put("/api/v1/rentals/trip-reviews/" + review + "/reply").with(operatorUser()), "{\"text\":\"Thank you!\"}")
                .andExpect(jsonPath("$.reply").value("Thank you!"));
        mvc.perform(get("/api/v1/rentals/trip-buses/" + slug))
                .andExpect(jsonPath("$.ratingCount").value(1))
                .andExpect(jsonPath("$.ratingAverage").value(4.0))
                .andExpect(jsonPath("$.operator.ratingCount").value(1));
        mvc.perform(get("/api/v1/rentals/trip-buses/" + slug + "/reviews"))
                .andExpect(jsonPath("$.items[0].comment").value("Sunil drove carefully"));

        // Reported and taken down: the ratings drop it.
        send(post("/api/v1/rentals/trip-reviews/" + review + "/report").with(traveller(shanika)), "{\"reason\":\"FALSE\"}")
                .andExpect(status().isAccepted());
        assertThat(body(mvc.perform(get("/api/v1/rentals/admin/reports").with(staff()))).toString()).contains(review, "\"BUS\"");
        mvc.perform(post("/api/v1/rentals/admin/reviews/" + review + "/hide").param("subject", "BUS").with(staff()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/rentals/trip-buses/" + slug)).andExpect(jsonPath("$.ratingCount").value(0));

        // A confirmed trip called off before it starts frees the bus's days.
        LocalDate later = today.plusDays(70);
        String second = planned(nimal, 20, later, later.plusDays(1)).get("id").asString();
        String booked = asked(nimal, second, id);
        quoted(booked, 40000);
        mvc.perform(post("/api/v1/rentals/trip-requests/" + booked + "/confirm").with(traveller(nimal))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/rentals/trips/" + second + "/cancel").with(traveller(nimal)))
                .andExpect(jsonPath("$.cancelled").value(true));
        assertThat(body(mvc.perform(get("/api/v1/rentals/trip-buses/" + id + "/busy")
                .param("from", later.toString()).param("to", later.plusDays(5).toString())))).isEmpty();
        assertThat(events(id)).contains("TripCompleted", "TripReviewPosted", "TripWithdrawn");
    }
}
