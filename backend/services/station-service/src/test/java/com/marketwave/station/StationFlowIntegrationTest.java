package com.marketwave.station;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.station.domain.Connector;
import com.marketwave.station.domain.Station;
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

import java.time.Instant;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Stations against real Postgres with PostGIS: an owner lists one, an admin approves it, people
 * find it near them, book a time and review it.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class StationFlowIntegrationTest {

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

    private static RequestPostProcessor user(UUID id, String name, String... roles) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                        .claim("roles", List.of(roles)).claim("email_verified", true))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private static RequestPostProcessor buyer(UUID id, String name) {
        return user(id, name, "BUYER");
    }

    private RequestPostProcessor staff() {
        return user(admin, "Admin", "ADMIN");
    }

    private static String profile(String name, String city, double[] at, String types, String chargers, int bays) {
        return """
                {"name":"%s","description":"Friendly and quick.","types":[%s],"phone":"081 222 3333",
                 "whatsapp":"077 123 4567","address":"No. 12, Main Street","city":"%s","latitude":%s,"longitude":%s,
                 "photos":[],"services":[{"name":"Full service","price":12500,"minutes":90},{"name":"Body wash","minutes":30}],
                 "chargers":[%s],
                 "hours":[{"day":"MON","opens":"06:00","closes":"22:00"},{"day":"TUE","opens":"06:00","closes":"22:00"},
                          {"day":"WED","opens":"06:00","closes":"22:00"},{"day":"THU","opens":"06:00","closes":"22:00"},
                          {"day":"FRI","opens":"06:00","closes":"22:00"},{"day":"SAT","opens":"06:00","closes":"22:00"},
                          {"day":"SUN","opens":"06:00","closes":"22:00"}],
                 "bays":%d,"bookingsOpen":true,"slotMinutes":60}""".formatted(name, types, city, at[0], at[1], chargers, bays);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private JsonNode create(String profile) throws Exception {
        var response = mvc.perform(post("/api/v1/stations").with(user(owner, "Owner", "BUYER"))
                .contentType(MediaType.APPLICATION_JSON).content(profile)).andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
        return json.readTree(response.getContentAsString());
    }

    private JsonNode approved(String profile) throws Exception {
        JsonNode station = create(profile);
        mvc.perform(post("/api/v1/stations/admin/" + station.get("id").asString() + "/approve").with(staff()))
                .andExpect(status().isOk());
        return station;
    }

    private ResultActions search(double[] at, String... params) throws Exception {
        var request = get("/api/v1/stations").param("lat", String.valueOf(at[0])).param("lng", String.valueOf(at[1]));
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request);
    }

    private List<String> slugs(ResultActions result) throws Exception {
        List<String> slugs = new ArrayList<>();
        body(result).get("items").forEach(item -> slugs.add(item.get("slug").asString()));
        return slugs;
    }

    private List<String> events(String stationId) {
        return jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", stationId).query(String.class).list();
    }

    /** Tomorrow at 10:00 in Colombo: always one of the stations' times. */
    private static Instant tomorrowAtTen() {
        return LocalDate.now(Station.ZONE).plusDays(1).atTime(10, 0).atZone(Station.ZONE).toInstant();
    }

    private ResultActions book(UUID who, String stationId, Instant at, String key) throws Exception {
        return mvc.perform(post("/api/v1/stations/" + stationId + "/bookings").with(buyer(who, "Customer"))
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
                .content("{\"startsAt\":\"%s\",\"phone\":\"077 765 4321\",\"note\":\"Grey Aqua\"}".formatted(at)));
    }

    @Test
    void aStationShowsOnlyOnceAnAdminApprovesIt() throws Exception {
        JsonNode station = create(profile("Hill Country Motors", "Kandy", KANDY, "\"SERVICE\"", "", 2));
        String id = station.get("id").asString();
        String slug = station.get("slug").asString();
        assertThat(station.get("status").asString()).isEqualTo("PENDING");

        // Waiting: hidden from the finder and from anyone but its owner and staff.
        assertThat(slugs(search(KANDY))).doesNotContain(slug);
        mvc.perform(get("/api/v1/stations/" + slug)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/stations/" + slug).with(buyer(nimal, "Nimal"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/stations/" + slug).with(user(owner, "Owner", "BUYER"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/stations/admin/pending").with(buyer(nimal, "Nimal"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/stations/admin/pending").with(staff()))
                .andExpect(jsonPath("$[?(@.slug == '%s')]".formatted(slug)).exists());

        // Turned down, fixed and sent again, then approved.
        mvc.perform(post("/api/v1/stations/admin/" + id + "/reject").with(staff()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Add a photo of the front\"}")).andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(get("/api/v1/stations/mine").with(user(owner, "Owner", "BUYER")))
                .andExpect(jsonPath("$[0].statusReason").value("Add a photo of the front"));
        mvc.perform(post("/api/v1/stations/" + id + "/resubmit").with(buyer(nimal, "Nimal"))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/stations/" + id + "/resubmit").with(user(owner, "Owner", "BUYER")))
                .andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(post("/api/v1/stations/admin/" + id + "/approve").with(staff()))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(get("/api/v1/stations/" + slug))
                .andExpect(jsonPath("$.services[0].name").value("Full service"))
                .andExpect(jsonPath("$.hours.length()").value(7))
                .andExpect(jsonPath("$.rating.count").value(0));
        assertThat(slugs(search(KANDY))).contains(slug);

        // Later edits go live without another approval; an old version is a conflict.
        JsonNode managed = body(mvc.perform(get("/api/v1/stations/" + id + "/manage").with(user(owner, "Owner", "BUYER"))));
        String edit = profile("Hill Country Motors & Wash", "Kandy", KANDY, "\"SERVICE\",\"WASH\"", "", 2)
                .replace("\"slotMinutes\":60}", "\"slotMinutes\":60,\"version\":" + managed.get("version").asLong() + "}");
        mvc.perform(put("/api/v1/stations/" + id).with(user(owner, "Owner", "BUYER")).contentType(MediaType.APPLICATION_JSON)
                .content(edit)).andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.name").value("Hill Country Motors & Wash"));
        mvc.perform(put("/api/v1/stations/" + id).with(user(owner, "Owner", "BUYER")).contentType(MediaType.APPLICATION_JSON)
                .content(edit)).andExpect(status().isConflict());

        assertThat(events(id)).containsExactly("StationRejected", "StationApproved");
    }

    @Test
    void theFinderSearchesARadiusAndFilters() throws Exception {
        String kandy = approved(profile("Peradeniya Service Point", "Kandy", KANDY, "\"SERVICE\"", "", 2))
                .get("slug").asString();
        String colombo = approved(profile("Colombo Fast Charge", "Colombo", COLOMBO, "\"CHARGING\"",
                "{\"connector\":\"CCS2\",\"powerKw\":60,\"howMany\":2},{\"connector\":\"TYPE2\",\"powerKw\":22,\"howMany\":4}", 2))
                .get("slug").asString();

        ResultActions nearKandy = search(KANDY, "radiusKm", "25");
        assertThat(slugs(nearKandy)).contains(kandy).doesNotContain(colombo);
        JsonNode card = body(nearKandy).get("items").get(0);
        assertThat(card.get("distanceKm").asDouble()).isLessThan(1);

        assertThat(slugs(search(KANDY, "radiusKm", "150"))).contains(kandy, colombo);
        assertThat(slugs(search(KANDY, "radiusKm", "150", "connector", "CCS2"))).contains(colombo).doesNotContain(kandy);
        assertThat(slugs(search(KANDY, "radiusKm", "150", "connector", "CHADEMO"))).doesNotContain(colombo);
        assertThat(slugs(search(KANDY, "radiusKm", "150", "type", "SERVICE"))).contains(kandy).doesNotContain(colombo);
        // Several types: stations of any of them (the service and wash page asks for both).
        assertThat(slugs(search(KANDY, "radiusKm", "150", "type", "SERVICE,WASH"))).contains(kandy).doesNotContain(colombo);
        assertThat(slugs(search(KANDY, "radiusKm", "150", "type", "WASH,CHARGING"))).contains(colombo).doesNotContain(kandy);
        assertThat(slugs(search(KANDY, "radiusKm", "150", "q", "fast charge"))).containsExactly(colombo);

        mvc.perform(get("/api/v1/stations/" + colombo))
                .andExpect(jsonPath("$.chargers[0].connector").value("CCS2"))
                .andExpect(jsonPath("$.chargers[1].howMany").value(4));
        mvc.perform(get("/api/v1/stations").param("lat", "7.2")).andExpect(jsonPath("$.code").value("INVALID_POINT"));

        // An offer shows on the card and the page.
        String colomboId = body(mvc.perform(get("/api/v1/stations/" + colombo))).get("id").asString();
        LocalDate today = LocalDate.now(Station.ZONE);
        mvc.perform(post("/api/v1/stations/" + colomboId + "/offers").with(user(owner, "Owner", "BUYER"))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Half price on Sundays","priceLabel":"Rs 45 per kWh","startsOn":"%s","endsOn":"%s"}"""
                        .formatted(today, today.plusDays(14)))).andExpect(status().isCreated());
        assertThat(slugs(search(KANDY, "radiusKm", "150", "offers", "true"))).contains(colombo).doesNotContain(kandy);
        mvc.perform(get("/api/v1/stations/" + colombo)).andExpect(jsonPath("$.offers[0].title").value("Half price on Sundays"));
    }

    @Test
    void theStationsInNumbers() throws Exception {
        JsonNode before = body(mvc.perform(get("/api/v1/stations/stats")));
        approved(profile("Matara Charge Point", "Matara", COLOMBO, "\"CHARGING\",\"WASH\"",
                "{\"connector\":\"CHADEMO\",\"powerKw\":50,\"howMany\":2},{\"connector\":\"TYPE2\",\"powerKw\":22,\"howMany\":3}", 2));
        approved(profile("Matara Motor Service", "Matara", KANDY, "\"SERVICE\"", "", 2));
        create(profile("Waiting Wash", "Matara", KANDY, "\"WASH\"", "", 2));

        // Anyone may read them; a station waiting for approval doesn't count.
        JsonNode after = body(mvc.perform(get("/api/v1/stations/stats")).andExpect(status().isOk()));
        JsonNode charging = after.get("charging");
        assertThat(charging.get("stations").asLong()).isEqualTo(before.get("charging").get("stations").asLong() + 1);
        assertThat(charging.get("chargers").asLong()).isEqualTo(before.get("charging").get("chargers").asLong() + 5);
        assertThat(charging.get("maxPowerKw").asDouble()).isGreaterThanOrEqualTo(50);
        List<String> connectors = new ArrayList<>();
        charging.get("connectors").forEach(connector -> connectors.add(connector.get("connector").asString()));
        assertThat(connectors).contains("CHADEMO", "TYPE2").isSortedAccordingTo((a, b) ->
                Connector.valueOf(a).compareTo(Connector.valueOf(b)));

        // The charging station that also washes counts as a wash station too, once.
        JsonNode service = after.get("service");
        JsonNode was = before.get("service");
        assertThat(service.get("stations").asLong()).isEqualTo(was.get("stations").asLong() + 2);
        assertThat(service.get("service").asLong()).isEqualTo(was.get("service").asLong() + 1);
        assertThat(service.get("wash").asLong()).isEqualTo(was.get("wash").asLong() + 1);
        assertThat(service.get("bookable").asLong()).isEqualTo(was.get("bookable").asLong() + 2);
    }

    @Test
    void hoursAreStoredAsSriLankaWallClockAndOpenNowFollowsThem() throws Exception {
        String allDay = profile("Round The Clock Charge", "Kandy", KANDY, "\"CHARGING\"",
                "{\"connector\":\"CCS2\",\"powerKw\":60,\"howMany\":1}", 1)
                .replaceAll("\"opens\":\"06:00\",\"closes\":\"22:00\"", "\"opens\":\"00:00\",\"closes\":\"23:59\"");
        JsonNode open = approved(allDay);
        String neverOpen = approved(profile("Closed Every Day Garage", "Kandy", KANDY, "\"SERVICE\"", "", 1)
                .replaceAll("\"hours\":\\[[^]]*]", "\"hours\":[]")).get("slug").asString();

        // Midnight is minute 0 and 08:00 would be 480, whatever the server's time zone.
        assertThat(jdbc.sql("SELECT opens || '-' || closes FROM station_hours WHERE station_id = :id AND day = 'MON'")
                .param("id", UUID.fromString(open.get("id").asString())).query(String.class).single()).isEqualTo("0-1439");
        assertThat(slugs(search(KANDY, "openNow", "true"))).contains(open.get("slug").asString()).doesNotContain(neverOpen);
        mvc.perform(get("/api/v1/stations/" + open.get("slug").asString()))
                .andExpect(jsonPath("$.hours[0].opens").value("00:00"))
                .andExpect(jsonPath("$.hours[0].closes").value("23:59"))
                .andExpect(jsonPath("$.openNow").value(true));
    }

    @Test
    void aTimeNeverTakesMoreCarsThanBays() throws Exception {
        String id = approved(profile("Two Bay Garage", "Kandy", KANDY, "\"SERVICE\"", "", 2)).get("id").asString();
        Instant ten = tomorrowAtTen();

        mvc.perform(get("/api/v1/stations/" + id + "/slots").param("date", LocalDate.now(Station.ZONE).plusDays(1).toString()))
                .andExpect(jsonPath("$[?(@.startsAt == '%s')].available".formatted(ten)).value(true));
        book(nimal, id, ten.plusSeconds(900), "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("NOT_A_SLOT"));
        book(owner, id, ten, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("OWN_STATION"));

        // The same key gives the same request back; a second request for the same time is refused.
        String key = "key-" + UUID.randomUUID();
        String first = body(book(nimal, id, ten, key).andExpect(status().isCreated())).get("id").asString();
        book(nimal, id, ten, key).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(first));
        book(nimal, id, ten, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("BOOKING_EXISTS"));

        List<String> requests = new ArrayList<>(List.of(first));
        for (int i = 0; i < 5; i++) {
            requests.add(body(book(UUID.randomUUID(), id, ten, "key-" + UUID.randomUUID()).andExpect(status().isCreated()))
                    .get("id").asString());
        }

        // Six requests for two bays, all accepted at once: two go through.
        List<Callable<Integer>> accepts = new ArrayList<>();
        for (String booking : requests) {
            accepts.add(() -> mvc.perform(post("/api/v1/stations/" + id + "/bookings/" + booking + "/accept")
                    .with(user(owner, "Owner", "BUYER"))).andReturn().getResponse().getStatus());
        }
        int accepted = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<Integer> result : pool.invokeAll(accepts)) {
                accepted += result.get() == 200 ? 1 : 0;
            }
        }
        assertThat(accepted).isEqualTo(2);
        assertThat(jdbc.sql("SELECT count(*) FROM bookings WHERE station_id = :id AND status = 'ACCEPTED'")
                .param("id", UUID.fromString(id)).query(Integer.class).single()).isEqualTo(2);

        // Full now: the time shows as taken and new requests are turned away.
        mvc.perform(get("/api/v1/stations/" + id + "/slots").param("date", LocalDate.now(Station.ZONE).plusDays(1).toString()))
                .andExpect(jsonPath("$[?(@.startsAt == '%s')].available".formatted(ten)).value(false));
        book(shanika, id, ten, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("SLOT_FULL"));

        // A customer cancels: the bay is free again.
        String acceptedId = jdbc.sql("SELECT id FROM bookings WHERE station_id = :id AND status = 'ACCEPTED' LIMIT 1")
                .param("id", UUID.fromString(id)).query(UUID.class).single().toString();
        UUID customer = jdbc.sql("SELECT customer_id FROM bookings WHERE id = :id").param("id", UUID.fromString(acceptedId))
                .query(UUID.class).single();
        mvc.perform(post("/api/v1/stations/bookings/" + acceptedId + "/cancel").with(buyer(UUID.randomUUID(), "Someone")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/stations/bookings/" + acceptedId + "/cancel").with(buyer(customer, "Customer")))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        book(shanika, id, ten, "key-" + UUID.randomUUID()).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/stations/bookings/mine").with(buyer(nimal, "Nimal")))
                .andExpect(jsonPath("$[0].stationName").value("Two Bay Garage"));
        mvc.perform(get("/api/v1/stations/" + id + "/bookings").with(buyer(nimal, "Nimal"))).andExpect(status().isNotFound());
        assertThat(events(id)).contains("BookingRequested", "BookingAccepted", "BookingCancelled");
    }

    @Test
    void onePersonOneReviewAndModeratorsTakeDownReportedOnes() throws Exception {
        JsonNode station = approved(profile("Sparkle Wash", "Kandy", KANDY, "\"WASH\"", "", 3));
        String id = station.get("id").asString();
        String slug = station.get("slug").asString();

        String review = body(mvc.perform(put("/api/v1/stations/" + id + "/reviews/mine").with(buyer(nimal, "Nimal Perera"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":2,\"comment\":\"Slow\"}"))
                .andExpect(status().isOk())).get("id").asString();
        // Writing again changes the same review.
        mvc.perform(put("/api/v1/stations/" + id + "/reviews/mine").with(buyer(nimal, "Nimal Perera"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4,\"comment\":\"Better the second time\"}"))
                .andExpect(jsonPath("$.id").value(review));
        mvc.perform(put("/api/v1/stations/" + id + "/reviews/mine").with(buyer(shanika, "Shanika"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}")).andExpect(status().isOk());
        mvc.perform(put("/api/v1/stations/" + id + "/reviews/mine").with(user(owner, "Owner", "BUYER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}")).andExpect(jsonPath("$.code").value("OWN_STATION"));
        mvc.perform(put("/api/v1/stations/" + id + "/reviews/mine").with(buyer(shanika, "Shanika"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":6}")).andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/stations/" + slug))
                .andExpect(jsonPath("$.rating.count").value(2))
                .andExpect(jsonPath("$.rating.average").value(4.5));
        mvc.perform(get("/api/v1/stations/" + slug + "/reviews").with(buyer(nimal, "Nimal Perera")))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.mine.comment").value("Better the second time"));

        mvc.perform(put("/api/v1/stations/" + id + "/reviews/" + review + "/reply").with(buyer(shanika, "Shanika"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Not mine\"}")).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/stations/" + id + "/reviews/" + review + "/reply").with(user(owner, "Owner", "BUYER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Thank you for coming back\"}"))
                .andExpect(jsonPath("$.reply").value("Thank you for coming back"));

        // Reported once per person; a moderator hides it and the average follows.
        mvc.perform(post("/api/v1/stations/reviews/" + review + "/report").with(buyer(shanika, "Shanika"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"FALSE\"}")).andExpect(status().isAccepted());
        mvc.perform(post("/api/v1/stations/reviews/" + review + "/report").with(buyer(shanika, "Shanika"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"FALSE\"}")).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/stations/admin/reports").with(staff()))
                .andExpect(jsonPath("$[?(@.reviewId == '%s')].reason".formatted(review)).value("FALSE"));
        mvc.perform(post("/api/v1/stations/admin/reviews/" + review + "/hide").with(staff())).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/stations/" + slug))
                .andExpect(jsonPath("$.rating.count").value(1))
                .andExpect(jsonPath("$.rating.average").value(5.0));
        mvc.perform(get("/api/v1/stations/admin/reports").with(staff()))
                .andExpect(jsonPath("$[?(@.reviewId == '%s')]".formatted(review)).doesNotExist());
        mvc.perform(put("/api/v1/stations/" + id + "/reviews/mine").with(buyer(nimal, "Nimal Perera"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":1}")).andExpect(jsonPath("$.code").value("REVIEW_HIDDEN"));
        assertThat(events(id)).containsExactly("StationApproved", "ReviewPosted", "ReviewPosted");
    }
}
