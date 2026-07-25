package com.marketwave.commerce;

import com.marketwave.commerce.infrastructure.messaging.ListingCopyConsumer;
import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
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
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reservations against real Postgres: the seller opens them, a buyer reserves, both sides work it through. */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class PreorderFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingCopyConsumer listings;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID seller = UUID.randomUUID();
    private final UUID nimal = UUID.randomUUID();

    private static RequestPostProcessor user(UUID id, String name, boolean verified) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                        .claim("roles", List.of("BUYER", "SELLER")).claim("email_verified", verified))
                .authorities(List.<GrantedAuthority>of(new SimpleGrantedAuthority("ROLE_BUYER"), new SimpleGrantedAuthority("ROLE_SELLER")));
    }

    private static RequestPostProcessor user(UUID id, String name) {
        return user(id, name, true);
    }

    private UUID liveAd() {
        UUID adId = UUID.randomUUID();
        Map<String, Object> listing = new HashMap<>(Map.of("adId", adId, "ownerId", seller, "title", "Honda Vezel 2016",
                "slug", "honda-vezel-" + adId.toString().substring(0, 6), "price", 8900000, "currency", "LKR"));
        listings.handle(json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", "ListingPublished",
                "aggregateType", "listing", "aggregateId", adId.toString(), "occurredAt", Instant.now().toString(),
                "payload", Map.of("adId", adId, "cause", "APPROVED", "listing", listing))));
        return adId;
    }

    private ResultActions open(UUID who, UUID adId, boolean enabled) throws Exception {
        return mvc.perform(put("/api/v1/preorders/settings/" + adId).with(user(who, "Kamal"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":%s,\"note\":\"Arriving next month\"}".formatted(enabled)));
    }

    private ResultActions reserve(UUID who, UUID adId, String key) throws Exception {
        var request = post("/api/v1/preorders").with(user(who, "Nimal Perera")).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"adId":"%s","phone":"077 123 4567","message":"Is the price negotiable?","offerAmount":8500000}
                        """.formatted(adId));
        return mvc.perform(key == null ? request : request.header("Idempotency-Key", key));
    }

    private ResultActions move(UUID who, String preorderId, String status) throws Exception {
        return mvc.perform(post("/api/v1/preorders/" + preorderId + "/status").with(user(who, "Someone"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"%s\"}".formatted(status)));
    }

    private List<String> events(String preorderId) {
        return jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", preorderId).query(String.class).list();
    }

    @Test
    void aBuyerReservesAndTheSellerWorksItThrough() throws Exception {
        UUID adId = liveAd();
        String key = "reserve-" + UUID.randomUUID();
        reserve(nimal, adId, key).andExpect(jsonPath("$.code").value("PREORDERS_CLOSED"));

        open(nimal, adId, true).andExpect(status().isForbidden());
        open(seller, adId, true).andExpect(jsonPath("$.enabled").value(true));
        mvc.perform(get("/api/v1/preorders/settings/" + adId))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.note").value("Arriving next month"));

        reserve(nimal, adId, null).andExpect(status().isBadRequest());
        reserve(seller, adId, "own-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("OWN_AD"));
        String preorderId = json.readTree(reserve(nimal, adId, key).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.role").value("BUYER"))
                .andExpect(jsonPath("$.moves[0]").value("CANCELLED"))
                .andReturn().getResponse().getContentAsString()).get("id").asString();

        // The same request again (a retry after a timeout) gives back the same reservation.
        reserve(nimal, adId, key).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(preorderId));
        reserve(nimal, adId, "second-" + UUID.randomUUID()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.preorderId").value(preorderId));

        mvc.perform(get("/api/v1/preorders/inbox").with(user(seller, "Kamal")))
                .andExpect(jsonPath("$[0].id").value(preorderId))
                .andExpect(jsonPath("$[0].role").value("SELLER"))
                .andExpect(jsonPath("$[0].phone").value("077 123 4567"))
                .andExpect(jsonPath("$[0].moves.length()").value(3));
        mvc.perform(get("/api/v1/preorders/" + preorderId).with(user(UUID.randomUUID(), "Stranger")))
                .andExpect(status().isNotFound());

        move(nimal, preorderId, "ACCEPTED").andExpect(jsonPath("$.code").value("INVALID_PREORDER_TRANSITION"));
        move(seller, preorderId, "CONTACTED").andExpect(jsonPath("$.preorder.status").value("CONTACTED"));
        mvc.perform(post("/api/v1/preorders/" + preorderId + "/messages").with(user(seller, "Kamal"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Come and see it on Saturday\"}"))
                .andExpect(jsonPath("$.messages[0].mine").value(true));
        mvc.perform(get("/api/v1/preorders/" + preorderId).with(user(nimal, "Nimal Perera")))
                .andExpect(jsonPath("$.messages[0].from").value("Seller"))
                .andExpect(jsonPath("$.messages[0].body").value("Come and see it on Saturday"));
        move(seller, preorderId, "ACCEPTED").andExpect(jsonPath("$.preorder.moves.length()").value(0));
        move(nimal, preorderId, "CANCELLED").andExpect(jsonPath("$.preorder.status").value("CANCELLED"));

        assertThat(events(preorderId)).containsExactly("PreorderCreated", "PreorderStatusChanged", "PreorderMessagePosted",
                "PreorderStatusChanged", "PreorderStatusChanged");

        // Once it is closed the buyer may reserve again.
        reserve(nimal, adId, "again-" + UUID.randomUUID()).andExpect(status().isCreated());
    }

    @Test
    void onlyVerifiedBuyersReserveLiveAds() throws Exception {
        UUID adId = liveAd();
        open(seller, adId, true);
        mvc.perform(post("/api/v1/preorders").with(user(nimal, "Nimal", false)).header("Idempotency-Key", "unverified-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":\"%s\",\"phone\":\"0771234567\"}".formatted(adId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        listings.handle(json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", "ListingUnpublished",
                "aggregateType", "listing", "aggregateId", adId.toString(), "occurredAt", Instant.now().toString(),
                "payload", Map.of("adId", adId, "status", "SOLD", "reason", "SOLD"))));
        reserve(nimal, adId, "sold-" + UUID.randomUUID()).andExpect(status().isNotFound());
    }
}
