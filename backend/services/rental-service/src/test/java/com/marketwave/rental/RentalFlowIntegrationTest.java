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
 * Rentals against real Postgres with PostGIS: an owner makes a profile and lists a vehicle, an
 * admin approves it, renters find it by place and dates, ask for days, and review it.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class RentalFlowIntegrationTest {

    /** Kandy and Colombo, about 95 km apart. */
    private static final double[] KANDY = {7.2906, 80.6337};
    private static final double[] COLOMBO = {6.9271, 79.8612};

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID owner = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private final UUID nimal = UUID.randomUUID();
    private final UUID shanika = UUID.randomUUID();
    private final LocalDate today = LocalDate.now(RentalVehicle.ZONE);

    private static RequestPostProcessor user(UUID id, String name, String... roles) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                        .claim("roles", List.of(roles)).claim("email_verified", true))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private static RequestPostProcessor renter(UUID id, String name) {
        return user(id, name, "BUYER");
    }

    private RequestPostProcessor ownerUser() {
        return user(owner, "Kamal", "BUYER");
    }

    private RequestPostProcessor staff() {
        return user(admin, "Admin", "ADMIN");
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String body)
            throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void profile(String city, double[] at) throws Exception {
        send(put("/api/v1/rentals/host").with(ownerUser()), """
                {"name":"Hill Country Rentals","kind":"BUSINESS","about":"Family-run since 2005.","phone":"081 222 3333",
                 "whatsapp":"077 123 4567","city":"%s","latitude":%s,"longitude":%s}""".formatted(city, at[0], at[1]))
                .andExpect(status().isOk());
    }

    private static String vehicle(String title, String city, double[] at, String driver, int seats) {
        return """
                {"title":"%s","category":"CAR","make":"Toyota","model":"Axio","year":2018,"transmission":"AUTOMATIC",
                 "fuel":"HYBRID","seats":%d,"luggage":2,"airConditioned":true,"features":["Bluetooth"],"photos":[],
                 "description":"Clean and economical.","city":"%s","latitude":%s,"longitude":%s,"dailyRate":8000,
                 "weeklyRate":45000,"kmPerDay":150,"extraKmRate":40,"deposit":25000,"driverOption":"%s",
                 "driverDailyRate":3500,"minAge":23,"licenceYears":2,"rules":"No smoking","minDays":1,"maxDays":30}"""
                .formatted(title, seats, city, at[0], at[1], driver);
    }

    private JsonNode listed(String title, String city, double[] at, String driver, int seats) throws Exception {
        var response = send(post("/api/v1/rentals/vehicles").with(ownerUser()), vehicle(title, city, at, driver, seats))
                .andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
        JsonNode created = json.readTree(response.getContentAsString());
        mvc.perform(post("/api/v1/rentals/admin/" + created.get("id").asString() + "/approve").with(staff()))
                .andExpect(status().isOk());
        return created;
    }

    private ResultActions ask(UUID who, String vehicleId, LocalDate from, LocalDate to, boolean driver, String key)
            throws Exception {
        return send(post("/api/v1/rentals/vehicles/" + vehicleId + "/bookings").with(renter(who, "Renter"))
                        .header("Idempotency-Key", key),
                """
                {"startsOn":"%s","endsOn":"%s","pickupMinute":540,"returnMinute":1080,"withDriver":%s,
                 "phone":"077 765 4321","pickupPlace":"Kandy railway station","message":"Family trip"}"""
                        .formatted(from, to, driver));
    }

    private List<String> slugs(ResultActions result) throws Exception {
        List<String> slugs = new ArrayList<>();
        body(result).get("items").forEach(item -> slugs.add(item.get("slug").asString()));
        return slugs;
    }

    private List<String> events(String vehicleId) {
        return jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", vehicleId).query(String.class).list();
    }

    @Test
    void anOwnerListsAVehicleAndItShowsOnceApproved() throws Exception {
        mvc.perform(get("/api/v1/rentals/host").with(ownerUser())).andExpect(status().isNoContent());
        send(post("/api/v1/rentals/vehicles").with(ownerUser()), vehicle("Toyota Axio", "Kandy", KANDY, "EITHER", 5))
                .andExpect(jsonPath("$.code").value("PROFILE_REQUIRED"));
        profile("Kandy", KANDY);

        var response = send(post("/api/v1/rentals/vehicles").with(ownerUser()),
                vehicle("Toyota Axio 2018 hybrid", "Kandy", KANDY, "EITHER", 5)).andReturn().getResponse();
        JsonNode created = json.readTree(response.getContentAsString());
        String id = created.get("id").asString();
        String slug = created.get("slug").asString();
        assertThat(created.get("status").asString()).isEqualTo("PENDING");

        mvc.perform(get("/api/v1/rentals/vehicles/" + slug)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/rentals/vehicles/" + slug).with(ownerUser())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/rentals/admin/pending").with(renter(nimal, "Nimal"))).andExpect(status().isForbidden());
        send(post("/api/v1/rentals/admin/" + id + "/reject").with(staff()), "{\"reason\":\"Add photos of the inside\"}")
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(post("/api/v1/rentals/vehicles/" + id + "/resubmit").with(ownerUser()))
                .andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(post("/api/v1/rentals/admin/" + id + "/approve").with(staff())).andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(get("/api/v1/rentals/vehicles/" + slug))
                .andExpect(jsonPath("$.host.name").value("Hill Country Rentals"))
                .andExpect(jsonPath("$.features[0]").value("Bluetooth"))
                .andExpect(jsonPath("$.driverDailyRate").value(3500));
        String hostSlug = body(mvc.perform(get("/api/v1/rentals/host").with(ownerUser()))).get("slug").asString();
        mvc.perform(get("/api/v1/rentals/owners/" + hostSlug)).andExpect(jsonPath("$.vehicles[0].slug").value(slug));
        mvc.perform(get("/api/v1/rentals/owners")).andExpect(jsonPath("$.items[?(@.slug == '%s')]".formatted(hostSlug)).exists());
        mvc.perform(get("/api/v1/rentals/owners").param("city", "kandy"))
                .andExpect(jsonPath("$.items[?(@.slug == '%s')].vehicles".formatted(hostSlug)).value(1));
        mvc.perform(get("/api/v1/rentals/owners").param("city", "Jaffna"))
                .andExpect(jsonPath("$.items[?(@.slug == '%s')]".formatted(hostSlug)).doesNotExist());
        mvc.perform(get("/api/v1/rentals/vehicles/by-id/" + id))
                .andExpect(jsonPath("$.ownerId").value(owner.toString()))
                .andExpect(jsonPath("$.available").value(true));

        // The owner pauses it: off the search, back when resumed.
        mvc.perform(post("/api/v1/rentals/vehicles/" + id + "/pause").with(ownerUser())).andExpect(jsonPath("$.status").value("PAUSED"));
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/vehicles").param("q", "axio 2018 hybrid")))).doesNotContain(slug);
        mvc.perform(post("/api/v1/rentals/vehicles/" + id + "/resume").with(ownerUser()));
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/vehicles").param("q", "axio 2018 hybrid")))).contains(slug);

        assertThat(events(id)).containsExactly("VehicleRejected", "VehicleApproved");
    }

    @Test
    void renterFindsVehiclesByPlaceDatesAndDriver() throws Exception {
        profile("Kandy", KANDY);
        String kandy = listed("Kandy self-drive Axio", "Kandy", KANDY, "SELF_DRIVE", 5).get("slug").asString();
        JsonNode van = listed("Colombo KDH van with driver", "Colombo", COLOMBO, "WITH_DRIVER", 14);
        String colombo = van.get("slug").asString();

        var near = mvc.perform(get("/api/v1/rentals/vehicles").param("lat", String.valueOf(KANDY[0]))
                .param("lng", String.valueOf(KANDY[1])).param("radiusKm", "25"));
        assertThat(slugs(near)).contains(kandy).doesNotContain(colombo);
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/vehicles").param("driver", "WITH_DRIVER"))))
                .contains(colombo).doesNotContain(kandy);
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/vehicles").param("seats", "10")))).contains(colombo).doesNotContain(kandy);

        // Taken days drop out of a search for them.
        String from = today.plusDays(10).toString();
        String to = today.plusDays(12).toString();
        send(post("/api/v1/rentals/vehicles/" + van.get("id").asString() + "/blocks").with(ownerUser()),
                "{\"startsOn\":\"%s\",\"endsOn\":\"%s\",\"note\":\"Servicing\"}".formatted(from, from)).andExpect(status().isCreated());
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/vehicles").param("from", from).param("to", to))))
                .contains(kandy).doesNotContain(colombo);
        assertThat(slugs(mvc.perform(get("/api/v1/rentals/vehicles").param("from", today.plusDays(13).toString())
                .param("to", today.plusDays(14).toString())))).contains(kandy, colombo);

        mvc.perform(get("/api/v1/rentals/vehicles/" + van.get("id").asString() + "/quote").param("from", from).param("to", to)
                        .param("withDriver", "true"))
                .andExpect(jsonPath("$.days").value(2))
                .andExpect(jsonPath("$.total").value(23000))
                .andExpect(jsonPath("$.kmIncluded").value(300));
        mvc.perform(get("/api/v1/rentals/vehicles/" + van.get("id").asString() + "/quote").param("from", from).param("to", to))
                .andExpect(jsonPath("$.code").value("DRIVER_OPTION"));
    }

    @Test
    void twoRentersNeverGetTheSameDays() throws Exception {
        profile("Kandy", KANDY);
        String id = listed("Kandy Prius for the week", "Kandy", KANDY, "EITHER", 5).get("id").asString();
        LocalDate from = today.plusDays(20);

        ask(nimal, id, from, from.plusDays(3), false, "key-nimal-first").andExpect(status().isCreated());
        ask(owner, id, from, from.plusDays(1), false, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("OWN_VEHICLE"));
        // The same key gives the same request back.
        ask(nimal, id, from, from.plusDays(3), false, "key-nimal-first").andExpect(status().isOk());
        ask(nimal, id, from.plusDays(1), from.plusDays(2), false, "key-" + UUID.randomUUID())
                .andExpect(jsonPath("$.code").value("BOOKING_EXISTS"));

        // Five renters ask for overlapping days; all are accepted at once: one goes through.
        List<String> requests = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            requests.add(body(ask(UUID.randomUUID(), id, from.plusDays(i % 3), from.plusDays(3 + i % 3), true,
                    "key-" + UUID.randomUUID()).andExpect(status().isCreated())).get("id").asString());
        }
        List<Callable<Integer>> accepts = new ArrayList<>();
        for (String booking : requests) {
            accepts.add(() -> mvc.perform(post("/api/v1/rentals/bookings/" + booking + "/accept").with(ownerUser()))
                    .andReturn().getResponse().getStatus());
        }
        int accepted = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(5)) {
            for (Future<Integer> result : pool.invokeAll(accepts)) {
                accepted += result.get() == 200 ? 1 : 0;
            }
        }
        assertThat(accepted).isEqualTo(1);

        // The calendar shows the taken days; new requests for them, and blocks over them, are refused.
        JsonNode busy = body(mvc.perform(get("/api/v1/rentals/vehicles/" + id + "/busy")
                .param("from", today.toString()).param("to", today.plusDays(60).toString())));
        assertThat(busy).hasSize(1);
        ask(shanika, id, from.plusDays(3), from.plusDays(4), false, "key-" + UUID.randomUUID())
                .andExpect(jsonPath("$.code").value("DATES_TAKEN"));
        send(post("/api/v1/rentals/vehicles/" + id + "/blocks").with(ownerUser()),
                "{\"startsOn\":\"%s\",\"endsOn\":\"%s\"}".formatted(from.plusDays(3), from.plusDays(3)))
                .andExpect(jsonPath("$.code").value("DATES_TAKEN"));

        // Nimal's earlier request still waits; the owner declines it, and Nimal sees why.
        String nimals = body(mvc.perform(get("/api/v1/rentals/bookings/mine").with(renter(nimal, "Nimal")))).get(0).get("id").asString();
        send(post("/api/v1/rentals/bookings/" + nimals + "/decline").with(ownerUser()), "{\"message\":\"Taken that week\"}")
                .andExpect(jsonPath("$.status").value("DECLINED"));
        mvc.perform(get("/api/v1/rentals/bookings/mine").with(renter(nimal, "Nimal")))
                .andExpect(jsonPath("$[0].ownerMessage").value("Taken that week"));
        mvc.perform(get("/api/v1/rentals/bookings/hosting").with(renter(nimal, "Nimal"))).andExpect(jsonPath("$.length()").value(0));
        assertThat(events(id)).contains("RentalRequested", "RentalAccepted", "RentalDeclined");
    }

    @Test
    void aRentalIsReviewedOnceItIsOverAndTheOwnersRatingFollows() throws Exception {
        profile("Kandy", KANDY);
        JsonNode car = listed("Kandy Vitz for town", "Kandy", KANDY, "SELF_DRIVE", 4);
        String id = car.get("id").asString();
        String booking = body(ask(nimal, id, today, today.plusDays(1), false, "key-" + UUID.randomUUID())).get("id").asString();
        mvc.perform(post("/api/v1/rentals/bookings/" + booking + "/accept").with(ownerUser())).andExpect(status().isOk());
        send(post("/api/v1/rentals/bookings/" + booking + "/deposit").with(ownerUser()),
                "{\"amount\":25000,\"reference\":\"Cash\",\"paidOn\":\"%s\"}".formatted(today))
                .andExpect(jsonPath("$.depositPaid").value(25000));

        // Not over yet: no review. The owner marks it returned: now it is.
        send(put("/api/v1/rentals/bookings/" + booking + "/review").with(renter(nimal, "Nimal Perera")), "{\"rating\":5}")
                .andExpect(jsonPath("$.code").value("NOT_YET"));
        mvc.perform(post("/api/v1/rentals/bookings/" + booking + "/complete").with(ownerUser()))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/v1/rentals/bookings/mine").with(renter(nimal, "Nimal Perera")))
                .andExpect(jsonPath("$[0].reviewable").value(true));
        String review = body(send(put("/api/v1/rentals/bookings/" + booking + "/review").with(renter(nimal, "Nimal Perera")),
                "{\"rating\":4,\"comment\":\"Clean and on time\"}")).get("id").asString();
        send(put("/api/v1/rentals/bookings/" + booking + "/review").with(renter(nimal, "Nimal Perera")),
                "{\"rating\":5,\"comment\":\"Clean and on time\"}").andExpect(jsonPath("$.id").value(review));
        send(put("/api/v1/rentals/reviews/" + review + "/reply").with(renter(shanika, "Shanika")), "{\"text\":\"Not mine\"}")
                .andExpect(status().isNotFound());
        send(put("/api/v1/rentals/reviews/" + review + "/reply").with(ownerUser()), "{\"text\":\"Thanks, Nimal!\"}")
                .andExpect(jsonPath("$.reply").value("Thanks, Nimal!"));

        mvc.perform(get("/api/v1/rentals/vehicles/" + car.get("slug").asString()))
                .andExpect(jsonPath("$.rating.count").value(1))
                .andExpect(jsonPath("$.rating.average").value(5.0))
                .andExpect(jsonPath("$.host.ratingCount").value(1));
        mvc.perform(get("/api/v1/rentals/vehicles/" + car.get("slug").asString() + "/reviews"))
                .andExpect(jsonPath("$.items[0].comment").value("Clean and on time"));

        // Reported and taken down: the ratings drop it.
        send(post("/api/v1/rentals/reviews/" + review + "/report").with(renter(shanika, "Shanika")), "{\"reason\":\"FALSE\"}")
                .andExpect(status().isAccepted());
        mvc.perform(post("/api/v1/rentals/admin/reviews/" + review + "/hide").with(staff())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/rentals/vehicles/" + car.get("slug").asString())).andExpect(jsonPath("$.rating.count").value(0));
        assertThat(events(id)).contains("RentalCompleted", "DepositRecorded", "RentalReviewPosted");

        mvc.perform(delete("/api/v1/rentals/vehicles/" + id + "/blocks/" + UUID.randomUUID()).with(ownerUser()))
                .andExpect(status().isNotFound());
    }
}
