package com.marketwave.commerce;

import com.marketwave.commerce.application.PreorderService;
import com.marketwave.commerce.infrastructure.messaging.ListingCopyConsumer;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.security.AuthenticatedUser;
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
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * Pre-orders against real Postgres: a dealer lists a vehicle on its way, buyers fill its
 * places, and the dealer moves people through the stages, messages them and records deposits.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class PreorderFlowIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingCopyConsumer listings;
    @Autowired
    private PreorderService preorders;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID dealer = UUID.randomUUID();
    private final UUID nimal = UUID.randomUUID();
    private final UUID shanika = UUID.randomUUID();
    private final UUID ravindu = UUID.randomUUID();

    private static RequestPostProcessor user(UUID id, String name) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", name)
                        .claim("roles", List.of("BUYER", "SELLER")).claim("email_verified", true))
                .authorities(List.<GrantedAuthority>of(new SimpleGrantedAuthority("ROLE_BUYER"), new SimpleGrantedAuthority("ROLE_SELLER")));
    }

    /** A customer of one dealer's website: their token names the dealer's store. */
    private static RequestPostProcessor customer(UUID id, UUID store) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Hiruni")
                        .claim("roles", List.of("CUSTOMER")).claim("site", store.toString()).claim("email_verified", true))
                .authorities(List.<GrantedAuthority>of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
    }

    private UUID liveAd(boolean preOrder) {
        return liveAd(preOrder, UUID.randomUUID());
    }

    private UUID liveAd(boolean preOrder, UUID store) {
        UUID adId = UUID.randomUUID();
        Map<String, Object> listing = new HashMap<>(Map.of("adId", adId, "ownerId", dealer, "storeId", store,
                "title", "BYD Atto 3 2026", "slug", "byd-atto-3-" + adId.toString().substring(0, 6), "price", 12900000,
                "currency", "LKR", "availability", preOrder ? "PRE_ORDER" : "IN_STOCK"));
        if (preOrder) {
            listing.put("expectedArrival", YearMonth.now().plusMonths(3).toString());
        }
        listings.handle(json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", "ListingPublished",
                "aggregateType", "listing", "aggregateId", adId.toString(), "occurredAt", Instant.now().toString(),
                "payload", Map.of("adId", adId, "cause", "APPROVED", "listing", listing))));
        return adId;
    }

    private ResultActions register(UUID who, UUID adId, String key) throws Exception {
        var request = post("/api/v1/preorders").with(user(who, "Buyer " + who.toString().substring(0, 4)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"adId\":\"%s\",\"phone\":\"077 123 4567\",\"message\":\"White, please\"}".formatted(adId));
        return mvc.perform(key == null ? request : request.header("Idempotency-Key", key));
    }

    private String id(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asString();
    }

    private ResultActions settings(UUID who, UUID adId, String body) throws Exception {
        return mvc.perform(put("/api/v1/preorders/ads/" + adId + "/settings").with(user(who, "Dealer"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private List<String> events(String aggregateId) {
        return jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", aggregateId).query(String.class).list();
    }

    @Test
    void buyersFillTheplacesAndTheDealerWorksThemThrough() throws Exception {
        UUID inStock = liveAd(false);
        register(nimal, inStock, "key-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("NOT_A_PREORDER"));

        UUID adId = liveAd(true);
        settings(nimal, adId, "{\"places\":2,\"open\":true}").andExpect(status().isForbidden());
        settings(dealer, adId, """
                {"places":2,"open":true,"note":"Arriving in March","stages":[
                  {"key":"registered","label":"Registered"},{"key":"shipping","label":"On the ship"},
                  {"label":"At Colombo port"},{"key":"delivered","label":"Handed over"}]}""")
                .andExpect(jsonPath("$.places").value(2))
                .andExpect(jsonPath("$.stages[2].key").value("at-colombo-port"));
        mvc.perform(get("/api/v1/preorders/ads/" + adId))
                .andExpect(jsonPath("$.preOrder").value(true))
                .andExpect(jsonPath("$.takesRegistrations").value(true))
                .andExpect(jsonPath("$.registered").value(0))
                .andExpect(jsonPath("$.note").value("Arriving in March"));

        // Registering: idempotent, one per buyer, never the dealer.
        register(nimal, adId, null).andExpect(status().isBadRequest());
        register(dealer, adId, "own-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("OWN_AD"));
        String key = "reg-" + UUID.randomUUID();
        String nimalsId = id(register(nimal, adId, key).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.stageLabel").value("Registered"))
                .andExpect(jsonPath("$.stageCount").value(4)));
        register(nimal, adId, key).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(nimalsId));
        register(nimal, adId, "again-" + UUID.randomUUID()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.preorderId").value(nimalsId));

        // The last place goes; registration closes, but the ad stays.
        String shanikasId = id(register(shanika, adId, "reg-" + UUID.randomUUID()).andExpect(status().isCreated()));
        register(ravindu, adId, "reg-" + UUID.randomUUID()).andExpect(jsonPath("$.code").value("PREORDERS_FULL"));
        mvc.perform(get("/api/v1/preorders/ads/" + adId))
                .andExpect(jsonPath("$.registered").value(2))
                .andExpect(jsonPath("$.takesRegistrations").value(false));

        // The dealer sees everyone, moves Nimal on and writes to everyone at once.
        mvc.perform(get("/api/v1/preorders/ads/" + adId + "/registrations").with(user(dealer, "Dealer")))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(nimalsId))
                .andExpect(jsonPath("$[0].email").value(nimal + "@example.com"));
        mvc.perform(get("/api/v1/preorders/ads/" + adId + "/registrations").with(user(nimal, "Nimal")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/preorders/ads/" + adId + "/stage").with(user(dealer, "Dealer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"preorderIds\":[\"%s\"],\"stageKey\":\"shipping\",\"note\":\"Left Shanghai on Monday\"}"
                                .formatted(nimalsId)))
                .andExpect(jsonPath("$.count").value(1));
        mvc.perform(post("/api/v1/preorders/ads/" + adId + "/broadcast").with(user(dealer, "Dealer"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"The ship is two days early\"}"))
                .andExpect(jsonPath("$.count").value(2));
        mvc.perform(post("/api/v1/preorders/" + nimalsId + "/deposit").with(user(dealer, "Dealer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":500000,\"reference\":\"TT-4432\",\"paidOn\":\"%s\"}".formatted(LocalDate.now().minusDays(1))))
                .andExpect(jsonPath("$.registration.deposit.amount").value(500000));

        // Nimal follows it from his account.
        mvc.perform(get("/api/v1/preorders/" + nimalsId).with(user(nimal, "Nimal")))
                .andExpect(jsonPath("$.registration.role").value("BUYER"))
                .andExpect(jsonPath("$.registration.stageLabel").value("On the ship"))
                .andExpect(jsonPath("$.steps[0].state").value("DONE"))
                .andExpect(jsonPath("$.steps[1].state").value("CURRENT"))
                .andExpect(jsonPath("$.steps[1].note").value("Left Shanghai on Monday"))
                .andExpect(jsonPath("$.steps[2].state").value("NEXT"))
                .andExpect(jsonPath("$.messages[0].broadcast").value(true))
                .andExpect(jsonPath("$.messages[0].from").value("Dealer"))
                .andExpect(jsonPath("$.history[*].kind").value(org.hamcrest.Matchers.contains("REGISTERED", "STAGE", "DEPOSIT")));

        // A stage someone is at can't go; places can't drop below who's registered.
        settings(dealer, adId, "{\"places\":2,\"open\":true,\"stages\":[{\"key\":\"registered\",\"label\":\"Registered\"},{\"key\":\"delivered\",\"label\":\"Handed over\"}]}")
                .andExpect(jsonPath("$.code").value("STAGE_IN_USE"));
        settings(dealer, adId, "{\"places\":1,\"open\":true}").andExpect(jsonPath("$.code").value("PLACES_BELOW_REGISTERED"));

        // Shanika cancels: a place frees up and Ravindu gets it.
        mvc.perform(post("/api/v1/preorders/" + shanikasId + "/cancel").with(user(shanika, "Shanika"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Bought one in stock\"}"))
                .andExpect(jsonPath("$.registration.status").value("CANCELLED"));
        register(ravindu, adId, "reg-" + UUID.randomUUID()).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/preorders/stats").with(user(dealer, "Dealer")))
                .andExpect(jsonPath("$.vehicles").value(1))
                .andExpect(jsonPath("$.places").value(2))
                .andExpect(jsonPath("$.registered").value(2))
                .andExpect(jsonPath("$.deposits").value(1));

        assertThat(events(nimalsId)).containsSubsequence("PreorderRegistered", "PreorderStageChanged",
                "PreorderMessagePosted", "PreorderDepositRecorded");
        assertThat(events(shanikasId)).contains("PreorderCancelled");
        assertThat(events(adId.toString())).contains("PreorderCapacityChanged");
    }

    @Test
    void aDealerWebsitesCustomerPreOrdersThatDealersVehiclesOnly() throws Exception {
        UUID store = UUID.randomUUID();
        UUID ours = liveAd(true, store);
        UUID anotherDealers = liveAd(true, UUID.randomUUID());
        UUID hiruni = UUID.randomUUID();
        String body = "{\"adId\":\"%s\",\"phone\":\"077 555 1212\"}";

        mvc.perform(post("/api/v1/preorders").with(customer(hiruni, store)).header("Idempotency-Key", "site-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(anotherDealers)))
                .andExpect(status().isNotFound());
        String id = id(mvc.perform(post("/api/v1/preorders").with(customer(hiruni, store))
                        .header("Idempotency-Key", "site-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(ours)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromWebsite").value(true)));

        // Their own pre-orders open to them; the dealer's pages don't.
        mvc.perform(get("/api/v1/preorders/mine").with(customer(hiruni, store)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/v1/preorders/" + id).with(customer(hiruni, store))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/preorders/stats").with(customer(hiruni, store)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("WEBSITE_ACCOUNT"));
        mvc.perform(get("/api/v1/preorders/ads").with(customer(hiruni, store))).andExpect(status().isForbidden());

        // The dealer sees the registration came from their website.
        mvc.perform(get("/api/v1/preorders/ads/" + ours + "/registrations").with(user(dealer, "Dealer")))
                .andExpect(jsonPath("$[0].fromWebsite").value(true));
    }

    @Test
    void placesAreNeverOverbookedWhenManyRegisterAtOnce() throws Exception {
        UUID adId = liveAd(true);
        preorders.changeSettings(new AuthenticatedUser(dealer, "dealer@example.com", "Dealer", Set.of("SELLER"), true),
                adId, new PreorderService.Settings(5, true, null, null));

        List<Callable<Boolean>> buyers = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            AuthenticatedUser buyer = new AuthenticatedUser(UUID.randomUUID(), "b" + i + "@example.com", "Buyer " + i,
                    Set.of("BUYER"), true);
            buyers.add(() -> {
                try {
                    preorders.register(buyer, new PreorderService.NewRegistration(adId, "0771234567", null, "key-" + UUID.randomUUID()));
                    return true;
                } catch (BusinessRuleException full) {
                    return false;
                }
            });
        }
        int registered = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (Future<Boolean> result : pool.invokeAll(buyers)) {
                registered += result.get() ? 1 : 0;
            }
        }

        assertThat(registered).isEqualTo(5);
        assertThat(jdbc.sql("SELECT count(*) FROM preorders WHERE ad_id = :adId AND status = 'ACTIVE'")
                .param("adId", adId).query(Integer.class).single()).isEqualTo(5);
    }
}
