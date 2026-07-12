package com.marketwave.commerce;

import com.marketwave.commerce.application.port.PaymentGateway;
import com.marketwave.commerce.domain.PaymentRepository;
import com.marketwave.commerce.infrastructure.messaging.ListingEventsConsumer;
import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.util.LinkedMultiValueMap;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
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
 * The slot saga and payments against real Postgres: listing events handed to the consumer as
 * Kafka would deliver them, purchases through the API, PayHere-style notifications through
 * the public webhook (signed by the mock gateway).
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class CommerceFlowIntegrationTest {

    private static final int CARS = 1;
    private static final int LORRIES = 7;
    private static final int BUSES = 8;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingEventsConsumer listings;
    @Autowired
    private PaymentGateway gateway;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID seller = UUID.randomUUID();

    private static RequestPostProcessor user(UUID id, String... roles) {
        List<String> all = roles.length == 0 ? List.of("BUYER", "SELLER") : List.of(roles);
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Kamal Perera")
                        .claim("roles", all).claim("email_verified", true))
                .authorities(all.stream().<org.springframework.security.core.GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    private String envelope(String type, UUID adId, Map<String, Object> payload) {
        return json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", type, "aggregateType", "listing",
                "aggregateId", adId.toString(), "occurredAt", Instant.now().toString(), "payload", payload));
    }

    private UUID submit(int categoryId) {
        UUID adId = UUID.randomUUID();
        submit(adId, categoryId);
        return adId;
    }

    private void submit(UUID adId, int categoryId) {
        listings.handle(envelope("ListingSubmitted", adId, Map.of("adId", adId, "ownerId", seller, "storeId", "",
                "categoryId", categoryId, "country", "LK", "renewal", false)));
    }

    private List<String> answers(UUID adId) {
        return jdbc.sql("SELECT event_type FROM outbox_events WHERE aggregate_id = :id ORDER BY id")
                .param("id", adId.toString()).query(String.class).list();
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private JsonNode entitlement(int categoryId) throws Exception {
        for (JsonNode row : body(mvc.perform(get("/api/v1/entitlements?country=LK").with(user(seller)))).get("categories")) {
            if (row.get("categoryId").asInt() == categoryId) {
                return row;
            }
        }
        throw new AssertionError("No entitlement row for category " + categoryId);
    }

    private MockHttpServletRequestBuilder buy(String key, int categoryId, String pack) {
        return post("/api/v1/payments").with(user(seller)).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":%d,\"pack\":\"%s\",\"country\":\"LK\"}".formatted(categoryId, pack));
    }

    @Test
    void sellersUseTheirFreeAdsFirstThenAreAskedToPay() throws Exception {
        List<UUID> ads = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            ads.add(submit(CARS));
        }

        assertThat(ads.subList(0, 3)).allSatisfy(ad -> assertThat(answers(ad)).containsExactly("SlotReserved"));
        assertThat(answers(ads.get(3))).containsExactly("SlotRejected");
        assertThat(jdbc.sql("SELECT payload ->> 'slotPrice' FROM outbox_events WHERE aggregate_id = :id")
                .param("id", ads.get(3).toString()).query(String.class).single()).isEqualTo("1500.00");
        JsonNode cars = entitlement(CARS);
        assertThat(cars.get("freeUsed").asInt()).isEqualTo(3);
        assertThat(cars.get("freeAdsPerMonth").asInt()).isEqualTo(3);
        assertThat(cars.get("waitingAds").get(0).asString()).isEqualTo(ads.get(3).toString());

        // A moderator rejects one: its free slot comes back, and the waiting ad gets it when resubmitted.
        listings.handle(envelope("ListingRejected", ads.get(0), Map.of("adId", ads.get(0), "ownerId", seller)));
        assertThat(entitlement(CARS).get("freeUsed").asInt()).isEqualTo(2);
        submit(ads.get(3), CARS);
        assertThat(answers(ads.get(3))).containsExactly("SlotRejected", "SlotReserved");

        // Going live uses the slot up for good; deleting it afterwards gives nothing back.
        listings.handle(envelope("ListingPublished", ads.get(1), Map.of("adId", ads.get(1), "cause", "APPROVED")));
        listings.handle(envelope("ListingRemoved", ads.get(1), Map.of("adId", ads.get(1), "previousStatus", "ACTIVE")));
        assertThat(entitlement(CARS).get("freeUsed").asInt()).isEqualTo(3);
    }

    @Test
    void buyingSlotsPublishesTheAdThatWasWaiting() throws Exception {
        submit(BUSES);
        submit(BUSES);
        UUID waiting = submit(BUSES);
        assertThat(answers(waiting)).containsExactly("SlotRejected");

        // Starting the purchase is idempotent on the key; reusing the key for something else is refused.
        JsonNode started = body(mvc.perform(buy("bus-slots-0001", BUSES, "SLOTS_5")).andExpect(status().isCreated()));
        String paymentId = started.at("/payment/id").asString();
        assertThat(started.at("/payment/amount").decimalValue()).isEqualByComparingTo("11250.00");
        assertThat(started.at("/checkout/actionUrl").asString()).isEqualTo("http://localhost:3000/billing/checkout/mock");
        mvc.perform(buy("bus-slots-0001", BUSES, "SLOTS_5")).andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.id").value(paymentId));
        mvc.perform(buy("bus-slots-0001", BUSES, "SLOTS_10")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        mvc.perform(buy("short", BUSES, "SLOTS_5")).andExpect(status().isBadRequest());

        // Paid (the mock reports back the way PayHere does): 5 credits, one goes straight to the waiting ad.
        mvc.perform(post("/api/v1/payments/" + paymentId + "/test-result").with(user(seller))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"succeed\":true}"))
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
        assertThat(answers(waiting)).containsExactly("SlotRejected", "SlotReserved");
        JsonNode buses = entitlement(BUSES);
        assertThat(buses.get("credits").asInt()).isEqualTo(4);
        assertThat(buses.get("waitingAds")).isEmpty();
        assertThat(jdbc.sql("SELECT count(*) FROM outbox_events WHERE event_type = 'PaymentSucceeded' AND aggregate_id = :id")
                .param("id", seller.toString()).query(Long.class).single()).isEqualTo(1);

        // Withdrawn before review: the paid credit goes back.
        listings.handle(envelope("ListingRemoved", waiting, Map.of("adId", waiting, "previousStatus", "PENDING_REVIEW")));
        assertThat(entitlement(BUSES).get("credits").asInt()).isEqualTo(5);
        JsonNode statement = body(mvc.perform(get("/api/v1/entitlements/statement").with(user(seller))));
        assertThat(statement.findValuesAsString("reason")).containsExactly("RELEASED", "RESERVED", "PURCHASE");
    }

    @Test
    void gatewayNotificationsAreTrustedOnlyWhenSignedAndAppliedOnce() throws Exception {
        String paymentId = body(mvc.perform(buy("car-slot-0001", CARS, "SLOTS_1"))).at("/payment/id").asString();
        Map<String, String> paid = gateway.simulate(payments.findById(UUID.fromString(paymentId)).orElseThrow(), true).orElseThrow();
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        paid.forEach(form::add);

        mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED).params(form))
                .andExpect(status().isOk()).andExpect(result -> assertThat(result.getResponse().getContentAsString()).isEqualTo("APPLIED"));
        mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED).params(form))
                .andExpect(status().isOk()).andExpect(result -> assertThat(result.getResponse().getContentAsString()).isEqualTo("DUPLICATE"));
        LinkedMultiValueMap<String, String> forged = new LinkedMultiValueMap<>(form);
        forged.set("status_code", "-2");
        mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED).params(forged))
                .andExpect(status().isBadRequest());

        assertThat(entitlement(CARS).get("credits").asInt()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT outcome FROM payment_webhook_events WHERE payment_id = :id ORDER BY received_at")
                .param("id", UUID.fromString(paymentId)).query(String.class).list()).containsExactly("APPLIED", "DUPLICATE");
        assertThat(jdbc.sql("SELECT count(*) FROM payment_webhook_events WHERE outcome = 'BAD_SIGNATURE' AND payload ->> 'order_id' = :id")
                .param("id", paymentId).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void twoAdsSubmittedAtOnceCannotShareTheLastFreeSlot() throws Exception {
        submit(LORRIES); // 2 free a month: one left
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<?>> runs = List.of(
                    pool.submit(() -> { start.await(); submit(first, LORRIES); return null; }),
                    pool.submit(() -> { start.await(); submit(second, LORRIES); return null; }));
            start.countDown();
            for (Future<?> run : runs) {
                run.get();
            }
        }
        List<String> outcomes = new ArrayList<>(answers(first));
        outcomes.addAll(answers(second));
        assertThat(outcomes).containsExactlyInAnyOrder("SlotReserved", "SlotRejected");
    }

    @Test
    void staleRequestsFromAReplayAreNotAnswered() {
        UUID adId = UUID.randomUUID();
        listings.handle(json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", "ListingSubmitted",
                "aggregateType", "listing", "aggregateId", adId.toString(),
                "occurredAt", Instant.now().minus(java.time.Duration.ofHours(3)).toString(),
                "payload", Map.of("adId", adId, "ownerId", seller, "categoryId", CARS, "country", "LK", "renewal", false))));

        // listing-service asks again, with a fresh request, for ads that are really still waiting.
        assertThat(answers(adId)).isEmpty();
        submit(adId, CARS);
        assertThat(answers(adId)).containsExactly("SlotReserved");
    }

    @Test
    void pricesArePublicAndOnlyAdminsChangeThem() throws Exception {
        JsonNode prices = body(mvc.perform(get("/api/v1/pricing?country=LK")).andExpect(status().isOk()));
        assertThat(prices.at("/defaults/freeAdsPerMonth").asInt()).isEqualTo(3);
        assertThat(prices.at("/defaults/slotPrice").decimalValue()).isEqualByComparingTo("1500.00");
        assertThat(prices.at("/defaults/packs/1/price").decimalValue()).isEqualByComparingTo("6750.00");
        assertThat(prices.get("categories").findValues("categoryId").stream().map(JsonNode::asInt)).contains(5, 6, 7, 8);

        LocalDate nextMonth = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).plusMonths(1);
        String change = """
                {"country":"LK","categoryId":1,"effectiveFrom":"%s","freeAdsPerMonth":2,"slotPrice":1800,"currency":"LKR"}
                """.formatted(nextMonth);
        mvc.perform(put("/api/v1/pricing/rules").with(user(seller)).contentType(MediaType.APPLICATION_JSON).content(change))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/pricing/rules").with(user(UUID.randomUUID(), "ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content(change))
                .andExpect(status().isOk()).andExpect(jsonPath("$.slotPrice").value(1800));
        // Scheduled for next month: this month's cars still cost the default.
        assertThat(body(mvc.perform(get("/api/v1/pricing?country=LK"))).get("categories").findValues("categoryId")
                .stream().map(JsonNode::asInt)).doesNotContain(CARS);
    }
}
