package com.marketwave.search;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import com.marketwave.search.infrastructure.messaging.ListingEventsConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Listing events in, search results out, against real PostGIS and Redis (Testcontainers).
 * Envelopes are handed to the consumer exactly as Kafka would deliver them.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class SearchFlowIntegrationTest {

    private static final Instant T0 = Instant.parse("2026-06-16T08:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingEventsConsumer consumer;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private StringRedisTemplate redis;

    private final JsonMapper json = JsonMapper.builder().build();

    private final UUID aquaKandy = UUID.randomUUID();
    private final UUID aquaColombo = UUID.randomUUID();
    private final UUID priusGalle = UUID.randomUUID();
    private final UUID civicColombo = UUID.randomUUID();
    private final UUID vezelKandy = UUID.randomUUID();

    @BeforeEach
    void freshIndex() {
        jdbc.sql("TRUNCATE ad_documents, saved_search_matches, saved_searches, processed_events, outbox_events").update();
        redis.execute((org.springframework.data.redis.core.RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
        publish(ad(aquaKandy, "2017 Toyota Aqua G grade", "toyota", "Toyota", "aqua", "Aqua", 2017, "HYBRID", "6750000", "Kandy")
                .with("description", "One owner, full service history, new hybrid battery"), T0);
        publish(ad(aquaColombo, "Toyota Aqua S 2015", "toyota", "Toyota", "aqua", "Aqua", 2015, "HYBRID", "5200000", "Colombo"), T0);
        publish(ad(priusGalle, "Toyota Prius S touring", "toyota", "Toyota", "prius", "Prius", 2016, "HYBRID", "7450000", "Galle"), T0);
        publish(ad(civicColombo, "Honda Civic EX turbo", "honda", "Honda", "civic", "Civic", 2019, "PETROL", "9800000", "Colombo")
                .with("latitude", new BigDecimal("6.9147")).with("longitude", new BigDecimal("79.8730")), T0);
        publish(ad(vezelKandy, "Honda Vezel Z grade", "honda", "Honda", "vezel", "Vezel", 2018, "HYBRID", "8200000", "Kandy"), T0);
    }

    // ── Fixtures ───────────────────────────────────────────────────────────────────────

    private static final class Listing extends LinkedHashMap<String, Object> {
        Listing with(String key, Object value) {
            put(key, value);
            return this;
        }
    }

    private static Listing ad(UUID id, String title, String brandSlug, String brand, String modelSlug, String model,
                              int year, String fuel, String price, String city) {
        Listing listing = new Listing();
        listing.with("adId", id).with("slug", title.toLowerCase().replace(' ', '-') + "-" + id.toString().substring(0, 6))
                .with("ownerId", UUID.randomUUID()).with("status", "ACTIVE").with("title", title)
                .with("categoryId", 1).with("categorySlug", "cars").with("categoryName", "Cars")
                .with("brandId", brand.length()).with("brandSlug", brandSlug).with("brandName", brand)
                .with("modelId", model.length()).with("modelSlug", modelSlug).with("modelName", model)
                .with("manufactureYear", year).with("mileageKm", 60000).with("fuelType", fuel)
                .with("transmission", "AUTOMATIC").with("condition", "USED").with("features", List.of())
                .with("price", new BigDecimal(price)).with("currency", "LKR").with("negotiable", true)
                .with("country", "LK").with("city", city).with("coverImageUrl", "http://media/" + id + ".jpg")
                .with("imageUrls", List.of("http://media/" + id + ".jpg")).with("publishedAt", T0.toString());
        return listing;
    }

    private void publish(Listing listing, Instant at) {
        deliver("ListingPublished", Map.of("adId", listing.get("adId"), "listing", listing), at);
    }

    private void unpublish(UUID adId, Instant at) {
        deliver("ListingUnpublished", Map.of("adId", adId, "status", "PAUSED", "reason", "PAUSED"), at);
    }

    private void deliver(String type, Map<String, Object> payload, Instant at) {
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("eventId", UUID.randomUUID());
        envelope.put("eventType", type);
        envelope.put("aggregateType", "listing");
        envelope.put("aggregateId", payload.get("adId").toString());
        envelope.put("occurredAt", at.toString());
        envelope.put("payload", payload);
        consumer.handle(json.writeValueAsString(envelope));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private List<String> ids(JsonNode page) {
        List<String> ids = new ArrayList<>();
        page.get("items").forEach(item -> ids.add(item.get("id").asString()));
        return ids;
    }

    private static RequestPostProcessor user(UUID id) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com")
                .claim("name", "Buyer").claim("roles", List.of("BUYER")).claim("email_verified", true));
    }

    // ── Searching ──────────────────────────────────────────────────────────────────────

    @Nested
    class Searching {

        @Test
        void keywordsFindMatchingAdsBestFirst() throws Exception {
            JsonNode page = body(mvc.perform(get("/api/v1/search/ads").param("q", "aqua battery")));

            assertThat(page.get("match").asString()).isEqualTo("EXACT");
            assertThat(page.get("sort").asString()).isEqualTo("RELEVANCE");
            assertThat(ids(page)).containsExactly(aquaKandy.toString());

            assertThat(ids(body(mvc.perform(get("/api/v1/search/ads").param("q", "aqua")))))
                    .containsExactlyInAnyOrder(aquaKandy.toString(), aquaColombo.toString());
        }

        @Test
        void filtersAndPagesByKeysetWithoutDuplicates() throws Exception {
            JsonNode first = body(mvc.perform(get("/api/v1/search/ads")
                    .param("brand", "toyota").param("sort", "price-low").param("limit", "2")));
            assertThat(ids(first)).containsExactly(aquaColombo.toString(), aquaKandy.toString());

            JsonNode second = body(mvc.perform(get("/api/v1/search/ads").param("brand", "toyota")
                    .param("sort", "price-low").param("limit", "2").param("cursor", first.get("nextCursor").asString())));
            assertThat(ids(second)).containsExactly(priusGalle.toString());
            assertThat(second.get("nextCursor").isNull()).isTrue();
        }

        @Test
        void findsAdsWithinARadiusNearestFirst() throws Exception {
            JsonNode page = body(mvc.perform(get("/api/v1/search/ads")
                    .param("near", "colombo").param("radiusKm", "15").param("sort", "nearest")));

            // The Civic has its own coordinates (1.6 km from the centre); the Aqua sits at the city centre.
            assertThat(ids(page)).containsExactly(aquaColombo.toString(), civicColombo.toString());
            assertThat(page.get("items").get(1).get("distanceKm").asDouble()).isBetween(1.0, 3.0);
        }

        @Test
        void fallsBackToSimilarSpellingsWhenNothingMatchesExactly() throws Exception {
            JsonNode page = body(mvc.perform(get("/api/v1/search/ads").param("q", "toyta aqua")));

            assertThat(page.get("match").asString()).isEqualTo("FUZZY");
            assertThat(ids(page)).contains(aquaKandy.toString(), aquaColombo.toString());
        }

        @Test
        void rejectsBadInputWithAProblem() throws Exception {
            mvc.perform(get("/api/v1/search/ads").param("near", "atlantis"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("UNKNOWN_PLACE"));
            mvc.perform(get("/api/v1/search/ads").param("yearMin", "2020").param("yearMax", "2010"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_RANGE"));
        }
    }

    // ── Facets, suggestions, stats ─────────────────────────────────────────────────────

    @Nested
    class Discovery {

        @Test
        void facetsCountEachDimensionWithoutItsOwnFilter() throws Exception {
            JsonNode facets = body(mvc.perform(get("/api/v1/search/facets").param("brand", "toyota")));

            assertThat(facets.get("total").asLong()).isEqualTo(3);
            // Choosing Toyota still shows the Hondas...
            assertThat(facets.get("brand").toString()).contains("\"value\":\"honda\"", "\"count\":2");
            // ...while the other dimensions are counted within Toyota.
            assertThat(facets.get("fuelType").get(0).get("value").asString()).isEqualTo("HYBRID");
            assertThat(facets.get("fuelType").get(0).get("count").asLong()).isEqualTo(3);
            assertThat(facets.get("model")).hasSize(2);
        }

        @Test
        void suggestsMakesThenModelsAsTheUserTypes() throws Exception {
            JsonNode suggestions = body(mvc.perform(get("/api/v1/search/suggest").param("q", "toy")));

            assertThat(suggestions.get("items").get(0).get("label").asString()).isEqualTo("Toyota");
            assertThat(suggestions.get("items").get(1).get("label").asString()).isEqualTo("Toyota Aqua");
            assertThat(suggestions.get("items").get(1).get("count").asLong()).isEqualTo(2);

            JsonNode byModel = body(mvc.perform(get("/api/v1/search/suggest").param("q", "vez")));
            assertThat(byModel.get("items").get(0).get("label").asString()).isEqualTo("Honda Vezel");
        }

        @Test
        void statsAndPlacesForTheHomePage() throws Exception {
            JsonNode stats = body(mvc.perform(get("/api/v1/search/stats").param("country", "LK")));
            assertThat(stats.get("total").asLong()).isEqualTo(5);
            assertThat(stats.get("brands").get(0).get("value").asString()).isEqualTo("toyota");

            JsonNode cities = body(mvc.perform(get("/api/v1/search/cities").param("q", "kan")));
            assertThat(cities.get(0).get("slug").asString()).isEqualTo("kandy");

            JsonNode nearest = body(mvc.perform(get("/api/v1/search/cities/nearest").param("lat", "7.28").param("lng", "80.62")));
            assertThat(nearest.get("slug").asString()).isEqualTo("kandy");
        }
    }

    // ── Projection correctness ─────────────────────────────────────────────────────────

    @Test
    void anOlderEventArrivingLateCannotResurrectAWithdrawnAd() throws Exception {
        unpublish(vezelKandy, T0.plusSeconds(60));
        // A redelivered, older ListingPublished: ignored, the tombstone is newer.
        publish(ad(vezelKandy, "Honda Vezel Z grade", "honda", "Honda", "vezel", "Vezel", 2018, "HYBRID", "8200000", "Kandy"),
                T0.plusSeconds(30));
        assertThat(ids(body(mvc.perform(get("/api/v1/search/ads").param("model", "vezel"))))).isEmpty();

        // Reactivated later: back in the results.
        publish(ad(vezelKandy, "Honda Vezel Z grade", "honda", "Honda", "vezel", "Vezel", 2018, "HYBRID", "8000000", "Kandy"),
                T0.plusSeconds(120));
        JsonNode page = body(mvc.perform(get("/api/v1/search/ads").param("model", "vezel")));
        assertThat(ids(page)).containsExactly(vezelKandy.toString());
        assertThat(page.get("items").get(0).get("price").decimalValue()).isEqualByComparingTo("8000000");
    }

    // ── Saved searches and alerts ──────────────────────────────────────────────────────

    @Nested
    class SavedSearches {

        private final UUID buyer = UUID.randomUUID();

        private String save(String name, String filtersJson) throws Exception {
            JsonNode saved = json.readTree(mvc.perform(post("/api/v1/saved-searches").with(user(buyer))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"" + name + "\",\"filters\":" + filtersJson + "}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString());
            return saved.get("id").asString();
        }

        private List<JsonNode> alerts() {
            return jdbc.sql("SELECT payload::text FROM outbox_events WHERE event_type = 'SavedSearchMatched' ORDER BY id")
                    .query(String.class).list().stream().map(json::readTree).toList();
        }

        @Test
        void aNewMatchingAdAlertsTheSearchOwnerOnce() throws Exception {
            String searchId = save("Honda under 9M", "{\"brand\":\"honda\",\"priceMax\":\"9000000\"}");
            UUID city = UUID.randomUUID();

            publish(ad(city, "Honda City 2016 hybrid", "honda", "Honda", "city", "City", 2016, "HYBRID", "4900000", "Kandy"),
                    T0.plusSeconds(10));
            publish(ad(UUID.randomUUID(), "Honda Accord 2020", "honda", "Honda", "accord", "Accord", 2020, "PETROL",
                    "12500000", "Colombo"), T0.plusSeconds(11));

            assertThat(alerts()).hasSize(1);
            JsonNode alert = alerts().getFirst();
            assertThat(alert.get("userId").asString()).isEqualTo(buyer.toString());
            assertThat(alert.get("adId").asString()).isEqualTo(city.toString());
            assertThat(alert.get("savedSearchId").asString()).isEqualTo(searchId);

            // Paused and reactivated: the same ad does not alert again.
            unpublish(city, T0.plusSeconds(20));
            publish(ad(city, "Honda City 2016 hybrid", "honda", "Honda", "city", "City", 2016, "HYBRID", "4800000", "Kandy"),
                    T0.plusSeconds(30));
            assertThat(alerts()).hasSize(1);

            JsonNode mine = body(mvc.perform(get("/api/v1/saved-searches").with(user(buyer))));
            assertThat(mine.get(0).get("matchCount").asInt()).isEqualTo(1);
        }

        @Test
        void sellersAreNotAlertedAboutTheirOwnAds() throws Exception {
            save("Any Vezel", "{\"model\":\"vezel\"}");

            publish(ad(UUID.randomUUID(), "My own Vezel", "honda", "Honda", "vezel", "Vezel", 2017, "HYBRID", "7000000", "Kandy")
                    .with("ownerId", buyer), T0.plusSeconds(10));

            assertThat(alerts()).isEmpty();
        }

        @Test
        void radiusAndKeywordAlerts() throws Exception {
            save("Hybrids near Kandy", "{\"q\":\"hybrid\",\"near\":\"kandy\",\"radiusKm\":\"20\"}");

            publish(ad(UUID.randomUUID(), "Toyota Axio hybrid", "toyota", "Toyota", "axio", "Axio", 2016, "HYBRID", "5500000",
                    "Peradeniya"), T0.plusSeconds(10));
            publish(ad(UUID.randomUUID(), "Toyota Axio hybrid", "toyota", "Toyota", "axio", "Axio", 2016, "HYBRID", "5500000",
                    "Jaffna"), T0.plusSeconds(11));

            assertThat(alerts()).singleElement().satisfies(alert ->
                    assertThat(alert.get("city").asString()).isEqualTo("Peradeniya"));
        }

        @Test
        void ownersManageTheirSearchesAndNobodyElseCan() throws Exception {
            String id = save("Aqua", "{\"model\":\"aqua\"}");

            mvc.perform(patch("/api/v1/saved-searches/" + id).with(user(buyer)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Aqua in Kandy\",\"alertsEnabled\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Aqua in Kandy"))
                    .andExpect(jsonPath("$.alertsEnabled").value(false))
                    .andExpect(jsonPath("$.queryString").value("model=aqua"));
            mvc.perform(delete("/api/v1/saved-searches/" + id).with(user(UUID.randomUUID())))
                    .andExpect(status().isNotFound());
            mvc.perform(delete("/api/v1/saved-searches/" + id).with(user(buyer)))
                    .andExpect(status().isNoContent());
            mvc.perform(get("/api/v1/saved-searches")).andExpect(status().isUnauthorized());
        }

        @Test
        void aSearchWithNoCriteriaCannotBeSaved() throws Exception {
            mvc.perform(post("/api/v1/saved-searches").with(user(buyer)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Everything\",\"filters\":{\"country\":\"LK\"}}"))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.code").value("SAVED_SEARCH_EMPTY"));
        }
    }
}
