package com.marketwave.listing;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import com.marketwave.listing.application.EngagementService;
import com.marketwave.listing.application.port.MediaStorage;
import com.marketwave.listing.infrastructure.ThumbnailatorImageResizerTest;
import com.marketwave.listing.infrastructure.messaging.SiteEventsConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The whole life of an ad against real Postgres and Redis (Testcontainers), photos kept in memory. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
@TestPropertySource(properties = "spring.cloud.config.enabled=false")
class ListingFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MediaStorage storage;

    @Autowired
    private EngagementService engagement;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private SiteEventsConsumer siteEvents;

    private final JsonMapper json = JsonMapper.builder().build();

    private static RequestPostProcessor user(UUID id, String... roles) {
        return jwt().jwt(token -> token.subject(id.toString())
                        .claim("email", id + "@example.com")
                        .claim("name", "Test User")
                        .claim("roles", List.of(roles))
                        .claim("email_verified", true))
                .authorities(java.util.Arrays.stream(roles)
                        .<org.springframework.security.core.GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toList());
    }

    private static String adJson(String title, String description, long price) {
        return """
                {"title":"%s","description":"%s","categoryId":1,"brandId":1,"modelId":1,"bodyTypeId":2,
                 "manufactureYear":2017,"registrationYear":2018,"mileageKm":62000,"fuelType":"HYBRID",
                 "transmission":"AUTOMATIC","condition":"USED","engineCc":1500,"color":"White",
                 "features":["AIR_CONDITIONING","REVERSE_CAMERA"],"price":%d,"currency":"LKR","negotiable":true,
                 "country":"LK","city":"Colombo","contactPhone":"+94 77 123 4567","showPhone":true}
                """.formatted(title, description, price);
    }

    private JsonNode body(org.springframework.test.web.servlet.ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String createAdWithPhoto(UUID seller, String title, long price) throws Exception {
        String adId = body(mvc.perform(post("/api/v1/ads").with(user(seller, "BUYER", "SELLER"))
                        .contentType(MediaType.APPLICATION_JSON).content(adJson(title, "Well maintained.", price)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(header().exists("ETag"))).get("id").asString();

        String photoId = body(mvc.perform(post("/api/v1/ads/" + adId + "/photos").with(user(seller, "SELLER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"view\":\"FRONT\",\"contentType\":\"image/png\",\"sizeBytes\":50000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadUrl").exists())).get("photo").get("id").asString();

        // The browser would PUT to uploadUrl; the test writes straight into storage.
        storage.write("ads/" + adId + "/" + photoId + "/original.png",
                ThumbnailatorImageResizerTest.png(1200, 900, false), "image/png");

        mvc.perform(post("/api/v1/ads/" + adId + "/photos/" + photoId + "/complete").with(user(seller, "SELLER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));
        awaitPhotoReady(seller, adId);
        return adId;
    }

    private void awaitPhotoReady(UUID seller, String adId) throws Exception {
        for (int attempt = 0; attempt < 50; attempt++) {
            JsonNode ad = body(mvc.perform(get("/api/v1/ads/" + adId + "/manage").with(user(seller, "SELLER"))));
            if ("READY".equals(ad.get("photos").get(0).get("status").asString())) {
                assertThat(ad.get("photos").get(0).get("thumbUrl").asString()).endsWith("/thumb.jpg");
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Photo never became READY");
    }

    @Test
    void adGoesFromDraftThroughReviewToLiveAndIsFound() throws Exception {
        UUID seller = UUID.randomUUID();
        UUID moderator = UUID.randomUUID();
        UUID buyer = UUID.randomUUID();
        String adId = createAdWithPhoto(seller, "Toyota Aqua 2017 hybrid", 6_750_000);

        // First ad of a new seller: flagged for a human, not live yet.
        mvc.perform(post("/api/v1/ads/" + adId + "/submit").with(user(seller, "SELLER")))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.moderationFlags[0]").value("NEW_SELLER"));
        mvc.perform(get("/api/v1/ads/" + adId)).andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/moderation/ads").with(user(moderator, "MODERATOR")))
                .andExpect(jsonPath("$.items[*].ad.id", org.hamcrest.Matchers.hasItem(adId)));
        mvc.perform(post("/api/v1/moderation/ads/" + adId + "/approve").with(user(buyer, "BUYER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/moderation/ads/" + adId + "/approve").with(user(moderator, "MODERATOR")))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Public page by slug, with names resolved and the seller card degraded gracefully
        // (identity-service is not running in this test).
        JsonNode detail = body(mvc.perform(get("/api/v1/ads/" + adId)).andExpect(status().isOk()));
        String slug = detail.get("slug").asString();
        mvc.perform(get("/api/v1/ads/" + slug))
                .andExpect(jsonPath("$.vehicle.brand").value("Toyota"))
                .andExpect(jsonPath("$.vehicle.model").value("Aqua"))
                .andExpect(jsonPath("$.vehicle.features[0].value").value("AIR_CONDITIONING"))
                .andExpect(jsonPath("$.vehicle.features[0].label").value("Air conditioning"))
                .andExpect(jsonPath("$.contactPhone").value("+94 77 123 4567"))
                .andExpect(jsonPath("$.seller").doesNotExist());

        mvc.perform(get("/api/v1/ads").param("brandId", "1").param("priceMax", "7000000"))
                .andExpect(jsonPath("$.items[*].id", org.hamcrest.Matchers.hasItem(adId)));

        Map<String, Object> published = jdbc.sql("""
                        SELECT payload->'listing'->>'coverImageUrl' AS cover, payload->>'cause' AS cause FROM outbox_events
                        WHERE event_type = 'ListingPublished' AND aggregate_id = :id""")
                .param("id", adId).query().singleRow();
        assertThat((String) published.get("cover")).endsWith("/medium.jpg");
        assertThat(published.get("cause")).isEqualTo("APPROVED");

        // Likes are idempotent; views are deduplicated per viewer and flushed in batches.
        mvc.perform(put("/api/v1/ads/" + adId + "/like").with(user(buyer, "BUYER"))).andExpect(jsonPath("$.likeCount").value(1));
        mvc.perform(put("/api/v1/ads/" + adId + "/like").with(user(buyer, "BUYER"))).andExpect(jsonPath("$.likeCount").value(1));
        mvc.perform(get("/api/v1/ads/liked").with(user(buyer, "BUYER"))).andExpect(jsonPath("$[0].id").value(adId));
        mvc.perform(post("/api/v1/ads/" + adId + "/views").with(user(buyer, "BUYER"))).andExpect(status().isAccepted());
        mvc.perform(post("/api/v1/ads/" + adId + "/views").with(user(buyer, "BUYER"))).andExpect(status().isAccepted());
        engagement.flushViews();
        mvc.perform(get("/api/v1/ads/" + adId).with(user(buyer, "BUYER")))
                .andExpect(jsonPath("$.viewCount").value(1))
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.likedByMe").value(true));

        // A dealer website's customer saves that dealer's vehicles only, and posts no ads.
        RequestPostProcessor customer = jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                        .claim("roles", List.of("CUSTOMER")).claim("site", UUID.randomUUID().toString())
                        .claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
        mvc.perform(put("/api/v1/ads/" + adId + "/like").with(customer)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/ads/liked").with(customer)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/ads").with(customer).contentType(MediaType.APPLICATION_JSON)
                        .content(adJson("Toyota Aqua 2017", "Hybrid, one owner.", 5_000_000)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("WEBSITE_ACCOUNT"));

        // Editing a live ad to add a phone number to the text sends it back to review.
        String etag = mvc.perform(get("/api/v1/ads/" + adId + "/manage").with(user(seller, "SELLER")))
                .andReturn().getResponse().getHeader("ETag");
        mvc.perform(put("/api/v1/ads/" + adId).with(user(seller, "SELLER")).header("If-Match", etag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adJson("Toyota Aqua 2017 hybrid", "Call 077 123 4567 anytime", 6_750_000)))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
        // The same ETag is now stale.
        mvc.perform(put("/api/v1/ads/" + adId).with(user(seller, "SELLER")).header("If-Match", etag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adJson("Toyota Aqua 2017 hybrid", "Well maintained.", 6_750_000)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void sellersAreToldWhyAModeratorRejectedOrTookDownTheirAd() throws Exception {
        UUID seller = UUID.randomUUID();
        UUID moderator = UUID.randomUUID();
        String rejected = createAdWithPhoto(seller, "Toyota Aqua 2017 hybrid", 6_750_000);
        mvc.perform(post("/api/v1/ads/" + rejected + "/submit").with(user(seller, "SELLER")));
        mvc.perform(post("/api/v1/moderation/ads/" + rejected + "/reject").with(user(moderator, "MODERATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"The photos show a different car\"}"))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        String takenDown = createAdWithPhoto(seller, "Toyota Axio 2016", 5_900_000);
        mvc.perform(post("/api/v1/ads/" + takenDown + "/submit").with(user(seller, "SELLER")));
        mvc.perform(post("/api/v1/moderation/ads/" + takenDown + "/approve").with(user(moderator, "MODERATOR")));
        mvc.perform(post("/api/v1/moderation/ads/" + takenDown + "/remove").with(user(moderator, "MODERATOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Reported as a scam\"}"));

        // notification-service builds the seller's message from these alone.
        Map<String, Object> rejection = jdbc.sql("""
                        SELECT payload->>'ownerId' AS owner, payload->>'title' AS title, payload->>'reason' AS reason
                        FROM outbox_events WHERE event_type = 'ListingRejected' AND aggregate_id = :id""")
                .param("id", rejected).query().singleRow();
        assertThat(rejection).containsEntry("owner", seller.toString())
                .containsEntry("title", "Toyota Aqua 2017 hybrid")
                .containsEntry("reason", "The photos show a different car");
        Map<String, Object> removal = jdbc.sql("""
                        SELECT payload->>'byModerator' AS moderated, payload->>'reason' AS reason
                        FROM outbox_events WHERE event_type = 'ListingRemoved' AND aggregate_id = :id""")
                .param("id", takenDown).query().singleRow();
        assertThat(removal).containsEntry("moderated", "true").containsEntry("reason", "Reported as a scam");
    }

    @Test
    void feedPagesStablyByPrice() throws Exception {
        UUID seller = UUID.randomUUID();
        UUID moderator = UUID.randomUUID();
        String city = "Galle-" + UUID.randomUUID().toString().substring(0, 6);
        for (long price : new long[]{5_000_000, 6_000_000, 7_000_000}) {
            String adId = createAdWithPhoto(seller, "Aqua for sale " + price, price);
            mvc.perform(put("/api/v1/ads/" + adId).with(user(seller, "SELLER")).contentType(MediaType.APPLICATION_JSON)
                    .content(adJson("Aqua for sale " + price, "Well maintained.", price).replace("Colombo", city)));
            mvc.perform(post("/api/v1/ads/" + adId + "/submit").with(user(seller, "SELLER")));
            mvc.perform(post("/api/v1/moderation/ads/" + adId + "/approve").with(user(moderator, "MODERATOR")));
        }

        JsonNode first = body(mvc.perform(get("/api/v1/ads").param("city", city).param("sort", "PRICE_LOW").param("limit", "2")));
        assertThat(first.get("items")).hasSize(2);
        assertThat(first.get("items").get(0).get("price").asInt()).isEqualTo(5_000_000);
        JsonNode second = body(mvc.perform(get("/api/v1/ads").param("city", city).param("sort", "PRICE_LOW")
                .param("limit", "2").param("cursor", first.get("nextCursor").asString())));
        assertThat(second.get("items")).hasSize(1);
        assertThat(second.get("items").get(0).get("price").asInt()).isEqualTo(7_000_000);
        assertThat(second.get("nextCursor").isNull()).isTrue();
    }

    @Test
    void onlySellersCreateAndOnlyOwnersManage() throws Exception {
        UUID seller = UUID.randomUUID();
        mvc.perform(post("/api/v1/ads").with(user(UUID.randomUUID(), "BUYER"))
                        .contentType(MediaType.APPLICATION_JSON).content(adJson("Toyota Aqua 2017", "x", 6_000_000)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SELLER_ROLE_REQUIRED"));

        String adId = body(mvc.perform(post("/api/v1/ads").with(user(seller, "SELLER"))
                .contentType(MediaType.APPLICATION_JSON).content(adJson("Toyota Aqua 2017", "x", 6_000_000)))).get("id").asString();

        mvc.perform(get("/api/v1/ads/" + adId + "/manage").with(user(UUID.randomUUID(), "SELLER")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/ads/" + adId + "/submit").with(user(seller, "SELLER")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PHOTOS_REQUIRED"));
        mvc.perform(delete("/api/v1/ads/" + adId).with(user(seller, "SELLER"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/ads/" + adId + "/manage").with(user(seller, "SELLER"))).andExpect(status().isNotFound());
    }

    @Test
    void modelMustBelongToTheChosenBrand() throws Exception {
        mvc.perform(post("/api/v1/ads").with(user(UUID.randomUUID(), "SELLER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adJson("Mismatched vehicle", "x", 6_000_000).replace("\"brandId\":1", "\"brandId\":2")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MODEL_MISMATCH"));
    }

    @Test
    void taxonomyIsPublic() throws Exception {
        mvc.perform(get("/api/v1/taxonomy"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("max-age=3600")))
                .andExpect(jsonPath("$.categories.length()").value(8))
                .andExpect(jsonPath("$.brands[?(@.name == 'Toyota')].popular").value(true));
        mvc.perform(get("/api/v1/taxonomy/brands/1/models")).andExpect(jsonPath("$[?(@.name == 'Aqua')]").exists());
    }

    private void storeEvent(String type, UUID storeId, Map<String, Object> payload) {
        siteEvents.handle(json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", type,
                "aggregateType", "store", "aggregateId", storeId.toString(), "occurredAt", Instant.now().toString(),
                "payload", payload)));
    }

    @Test
    void dealersPostAdsForTheirStoreAndNobodyElseCan() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        storeEvent("StoreCreated", storeId, Map.of("storeId", storeId, "handle", "lanka-auto", "name", "Lanka Auto",
                "ownerId", owner, "country", "LK", "city", "Kandy"));
        String request = adJson("Toyota Premio 2018 G superior", "Dealer maintained.", 9_500_000)
                .replace("\"showPhone\":true}", "\"showPhone\":true,\"storeId\":\"" + storeId + "\"}");

        mvc.perform(post("/api/v1/ads").with(user(UUID.randomUUID(), "BUYER", "SELLER"))
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("STORE_ACCESS_DENIED"));
        String adId = body(mvc.perform(post("/api/v1/ads").with(user(owner, "BUYER", "SELLER"))
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.storeId").value(storeId.toString()))).get("id").asString();

        // A later rename reaches listing through StoreUpdated; the ad shows the store as it is now.
        storeEvent("StoreUpdated", storeId, Map.of("storeId", storeId, "handle", "lanka-auto", "name", "Lanka Auto Traders",
                "city", "Kandy"));
        mvc.perform(get("/api/v1/ads/" + adId).with(user(owner, "SELLER")))
                .andExpect(jsonPath("$.store.handle").value("lanka-auto"))
                .andExpect(jsonPath("$.store.name").value("Lanka Auto Traders"));
    }
}
