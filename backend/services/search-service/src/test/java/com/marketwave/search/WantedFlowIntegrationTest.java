package com.marketwave.search;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import com.marketwave.search.infrastructure.messaging.ListingEventsConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Wanted requests against real PostGIS: posted through the API, matched as listing events arrive. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class WantedFlowIntegrationTest {

    private static final Instant T0 = Instant.parse("2026-07-27T08:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingEventsConsumer consumer;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();

    @BeforeEach
    void clean() {
        jdbc.sql("TRUNCATE wanted_matches, wanted_requests, ad_documents, saved_search_matches, saved_searches, "
                 + "processed_events, outbox_events").update();
    }

    private static RequestPostProcessor user(UUID id, String name, boolean verified) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                .claim("roles", List.of("BUYER", "SELLER")).claim("email_verified", verified));
    }

    private Map<String, Object> ad(UUID id, String title, String fuel, String body, String price, String city) {
        Map<String, Object> listing = new LinkedHashMap<>();
        listing.put("adId", id);
        listing.put("slug", title.toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + id.toString().substring(0, 6));
        listing.put("ownerId", UUID.randomUUID());
        listing.put("status", "ACTIVE");
        listing.put("title", title);
        listing.put("categoryId", 1);
        listing.put("categorySlug", "cars");
        listing.put("categoryName", "Cars");
        listing.put("brandId", 1);
        listing.put("brandSlug", "toyota");
        listing.put("brandName", "Toyota");
        listing.put("modelId", 1);
        listing.put("modelSlug", "aqua");
        listing.put("modelName", "Aqua");
        listing.put("bodyTypeId", 2);
        listing.put("bodyTypeSlug", body);
        listing.put("bodyTypeName", body);
        listing.put("manufactureYear", 2017);
        listing.put("mileageKm", 60000);
        listing.put("fuelType", fuel);
        listing.put("transmission", "AUTOMATIC");
        listing.put("condition", "USED");
        listing.put("features", List.of());
        listing.put("price", new BigDecimal(price));
        listing.put("currency", "LKR");
        listing.put("negotiable", true);
        listing.put("country", "LK");
        listing.put("city", city);
        listing.put("coverImageUrl", "http://media/" + id + ".jpg");
        listing.put("imageUrls", List.of());
        listing.put("publishedAt", T0.toString());
        return listing;
    }

    private void publish(Map<String, Object> listing) {
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("eventId", UUID.randomUUID());
        envelope.put("eventType", "ListingPublished");
        envelope.put("aggregateType", "listing");
        envelope.put("aggregateId", listing.get("adId").toString());
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("payload", Map.of("adId", listing.get("adId"), "listing", listing));
        consumer.handle(json.writeValueAsString(envelope));
    }

    private ResultActions postRequest(UUID who, boolean verified, String filters) throws Exception {
        return mvc.perform(post("/api/v1/wanted").with(user(who, "Nimal Perera", verified)).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title":"Looking for a hybrid hatchback","description":"For my daily commute, low mileage please",
                         "filters":%s}
                        """.formatted(filters)));
    }

    private List<Map<String, Object>> wantedEvents() {
        return jdbc.sql("SELECT payload::text FROM outbox_events WHERE event_type = 'WantedMatched' ORDER BY id")
                .query(String.class).list().stream()
                .map(payload -> json.readValue(payload, Map.class))
                .map(map -> (Map<String, Object>) map)
                .toList();
    }

    @Test
    void newAdsThatFitAreMatchedToOpenRequestsOnce() throws Exception {
        postRequest(buyer, false, "{\"fuel\":\"hybrid\"}").andExpect(status().isForbidden());
        postRequest(buyer, true, "{}").andExpect(jsonPath("$.code").value("WANTED_REQUEST_EMPTY"));
        String id = json.readTree(postRequest(buyer, true,
                        "{\"fuel\":\"hybrid\",\"body\":\"hatchback\",\"priceMax\":\"7000000\",\"near\":\"kandy\",\"q\":\"ignored\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.buyerName").value("Nimal P."))
                .andExpect(jsonPath("$.placeName").value("Kandy"))
                .andExpect(jsonPath("$.budget").value(7000000))
                .andExpect(jsonPath("$.queryString").value("country=LK&body=hatchback&fuel=hybrid&priceMax=7000000&near=kandy"))
                .andReturn().getResponse().getContentAsString()).get("id").asString();

        // Anyone can read the board; the buyer sees which requests are theirs.
        mvc.perform(get("/api/v1/wanted")).andExpect(jsonPath("$[0].id").value(id)).andExpect(jsonPath("$[0].mine").value(false));
        mvc.perform(get("/api/v1/wanted").with(user(buyer, "Nimal Perera", true))).andExpect(jsonPath("$[0].mine").value(true));

        UUID aqua = UUID.randomUUID();
        publish(ad(aqua, "Toyota Aqua G", "HYBRID", "hatchback", "6750000", "Kandy"));
        publish(ad(aqua, "Toyota Aqua G", "HYBRID", "hatchback", "6750000", "Kandy"));                // re-published
        publish(ad(UUID.randomUUID(), "Toyota Vitz", "PETROL", "hatchback", "5200000", "Kandy"));      // wrong fuel
        publish(ad(UUID.randomUUID(), "Toyota Aqua S", "HYBRID", "hatchback", "6100000", "Jaffna"));   // too far
        Map<String, Object> mine = ad(UUID.randomUUID(), "Toyota Aqua X", "HYBRID", "hatchback", "6500000", "Kandy");
        mine.put("ownerId", buyer);
        publish(mine);                                                                                 // the buyer's own

        assertThat(wantedEvents()).singleElement().satisfies(event -> {
            assertThat(event).containsEntry("requestId", id).containsEntry("buyerId", buyer.toString())
                    .containsEntry("adId", aqua.toString()).containsEntry("offered", false);
        });
        mvc.perform(get("/api/v1/wanted/" + id + "/matches").with(user(buyer, "Nimal Perera", true)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].adId").value(aqua.toString()))
                .andExpect(jsonPath("$[0].live").value(true));
        mvc.perform(get("/api/v1/wanted/" + id + "/matches").with(user(seller, "Kamal", true))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/wanted/" + id)).andExpect(jsonPath("$.matchCount").value(1));
    }

    @Test
    void sellersOfferTheirLiveAdsAndBuyersCloseRequests() throws Exception {
        String id = json.readTree(postRequest(buyer, true, "{\"body\":\"hatchback\",\"priceMax\":\"7000000\"}")
                .andReturn().getResponse().getContentAsString()).get("id").asString();
        UUID vezel = UUID.randomUUID();
        Map<String, Object> listing = ad(vezel, "Honda Vezel RS", "HYBRID", "crossover", "8200000", "Colombo");
        listing.put("ownerId", seller);
        publish(listing);
        assertThat(wantedEvents()).isEmpty();

        String offer = "{\"adId\":\"%s\",\"message\":\"A little over budget, but worth a look\"}".formatted(vezel);
        mvc.perform(post("/api/v1/wanted/" + id + "/offers").with(user(seller, "Kamal", true))
                        .contentType(MediaType.APPLICATION_JSON).content(offer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.offered").value(true));
        mvc.perform(post("/api/v1/wanted/" + id + "/offers").with(user(seller, "Kamal", true))
                        .contentType(MediaType.APPLICATION_JSON).content(offer))
                .andExpect(status().isConflict());
        // Only your own live ads, and not to your own request.
        mvc.perform(post("/api/v1/wanted/" + id + "/offers").with(user(UUID.randomUUID(), "Sunil", true))
                        .contentType(MediaType.APPLICATION_JSON).content(offer))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/wanted/" + id + "/offers").with(user(buyer, "Nimal Perera", true))
                        .contentType(MediaType.APPLICATION_JSON).content(offer))
                .andExpect(jsonPath("$.code").value("OWN_WANTED_REQUEST"));

        assertThat(wantedEvents()).singleElement().satisfies(event -> assertThat(event)
                .containsEntry("offered", true).containsEntry("message", "A little over budget, but worth a look"));
        mvc.perform(get("/api/v1/wanted/" + id + "/matches").with(user(buyer, "Nimal Perera", true)))
                .andExpect(jsonPath("$[0].offered").value(true));

        mvc.perform(post("/api/v1/wanted/" + id + "/close").with(user(buyer, "Nimal Perera", true)))
                .andExpect(jsonPath("$.open").value(false));
        mvc.perform(get("/api/v1/wanted")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/wanted/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/wanted/mine").with(user(buyer, "Nimal Perera", true)))
                .andExpect(jsonPath("$[0].open").value(false));
        mvc.perform(post("/api/v1/wanted/" + id + "/offers").with(user(seller, "Kamal", true))
                        .contentType(MediaType.APPLICATION_JSON).content(offer))
                .andExpect(status().isNotFound());
    }
}
