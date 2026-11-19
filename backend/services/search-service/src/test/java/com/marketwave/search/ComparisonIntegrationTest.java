package com.marketwave.search;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import com.marketwave.search.application.port.ComparisonWriter;
import com.marketwave.search.domain.compare.WriteUp;
import com.marketwave.search.infrastructure.messaging.ListingEventsConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Comparisons against real Postgres and Redis, with a stand-in for the model: the facts and
 * differences, one write-up per pair however many ask at once, shared in either order, written
 * again when an ad changes, kept to the facts, limited per visitor, and sold vehicles.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class, ComparisonIntegrationTest.Writer.class})
class ComparisonIntegrationTest {

    /** Stands in for the model: counts calls, answers with {@link #answer}, and can hold every call at {@link #gate}. */
    static final class FakeWriter implements ComparisonWriter {
        final AtomicInteger calls = new AtomicInteger();
        volatile WriteUp answer;
        volatile CountDownLatch gate;

        @Override
        public boolean available() {
            return true;
        }

        @Override
        public String model() {
            return "fake:writer";
        }

        @Override
        public Optional<WriteUp> write(String brief) {
            calls.incrementAndGet();
            CountDownLatch waitFor = gate;
            if (waitFor != null) {
                try {
                    waitFor.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return Optional.ofNullable(answer);
        }
    }

    @TestConfiguration
    static class Writer {
        @Bean
        @Primary
        FakeWriter fakeWriter() {
            return new FakeWriter();
        }
    }

    private static WriteUp writeUp(String summary, String firstPro) {
        return new WriteUp(summary, List.of(firstPro), List.of("first-con"), List.of("city driving"), List.of("service records"),
                List.of("second-pro"), List.of("second-con"), List.of("long trips"), List.of("the hybrid battery"),
                List.of("Both models are generally known for low running costs."), "FIRST", "It costs less for most buyers.");
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingEventsConsumer consumer;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private FakeWriter writer;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void clean() {
        jdbc.sql("TRUNCATE ad_comparison_reports, ad_comparisons, ad_documents, processed_events, outbox_events").update();
        redis.execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
        writer.calls.set(0);
        writer.gate = null;
        writer.answer = writeUp("The first costs less; the second is newer.", "first-pro");
    }

    /** An ad as listing-service would publish it; returns its slug. */
    private String publish(UUID id, String category, String brand, String model, int year, String price, int mileage, int engineCc,
                           List<String> features, String eventType, Instant at) {
        Map<String, Object> listing = new LinkedHashMap<>();
        listing.put("adId", id);
        listing.put("slug", model.toLowerCase() + "-" + year + "-" + id.toString().substring(0, 6));
        listing.put("ownerId", UUID.randomUUID());
        listing.put("status", "ACTIVE");
        listing.put("title", brand + " " + model + " " + year);
        listing.put("categoryId", category.length());
        listing.put("categorySlug", category);
        listing.put("categoryName", category);
        listing.put("brandId", brand.length());
        listing.put("brandSlug", brand.toLowerCase());
        listing.put("brandName", brand);
        listing.put("modelId", model.length());
        listing.put("modelSlug", model.toLowerCase());
        listing.put("modelName", model);
        listing.put("manufactureYear", year);
        listing.put("mileageKm", mileage);
        listing.put("fuelType", "HYBRID");
        listing.put("transmission", "AUTOMATIC");
        listing.put("condition", "USED");
        listing.put("engineCc", engineCc);
        listing.put("features", features);
        listing.put("price", new BigDecimal(price));
        listing.put("currency", "LKR");
        listing.put("negotiable", true);
        listing.put("country", "LK");
        listing.put("city", "Kandy");
        listing.put("imageUrls", List.of());
        listing.put("publishedAt", at.toString());
        event(id, eventType, Map.of("adId", id, "listing", listing), at);
        return (String) listing.get("slug");
    }

    private String car(UUID id, String model, int year, String price, int mileage, Instant at) {
        return publish(id, "cars", "Toyota", model, year, price, mileage, 1500, List.of("Reverse camera"), "ListingPublished", at);
    }

    private void event(UUID id, String type, Map<String, Object> payload, Instant at) {
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("eventId", UUID.randomUUID());
        envelope.put("eventType", type);
        envelope.put("aggregateType", "listing");
        envelope.put("aggregateId", id.toString());
        envelope.put("occurredAt", at.toString());
        envelope.put("payload", payload);
        consumer.handle(json.writeValueAsString(envelope));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private JsonNode compare(String left, String right) throws Exception {
        return body(mvc.perform(get("/api/v1/compare/{left}/{right}", left, right)).andExpect(status().isOk()));
    }

    private ResultActions start(String left, String right, String visitor) throws Exception {
        // As the gateway sends it: the visitor's address, worked out at the edge.
        return mvc.perform(post("/api/v1/compare/{left}/{right}/write-up", left, right).header("X-MarketWave-Client", visitor));
    }

    /** Polls until the write-up has this status (the model runs in the background). */
    private JsonNode until(String left, String right, String wanted) throws Exception {
        JsonNode view = null;
        for (int i = 0; i < 100; i++) {
            view = compare(left, right);
            if (view.at("/writeUp/status").asString().equals(wanted)) {
                return view;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Still " + view.at("/writeUp/status").asString() + ", not " + wanted);
    }

    private static RequestPostProcessor someone() {
        UUID id = UUID.randomUUID();
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Reader")
                        .claim("roles", List.of("BUYER")).claim("email_verified", true))
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
    }

    @Test
    void twoCarsSideBySideWithOneWriteUpForEveryoneInEitherOrder() throws Exception {
        UUID aquaId = UUID.randomUUID();
        UUID fitId = UUID.randomUUID();
        Instant at = Instant.parse("2026-10-01T08:00:00Z");
        String aqua = car(aquaId, "Aqua", 2017, "6450000", 68_000, at);
        String fit = car(fitId, "Fit", 2018, "6900000", 45_000, at);

        JsonNode view = compare(aqua, fit);
        assertThat(view.at("/left/slug").asString()).isEqualTo(aqua);
        assertThat(view.at("/right/year").asInt()).isEqualTo(2018);
        assertThat(view.at("/writeUp/status").asString()).isEqualTo("NONE");
        // Cheaper on the left; newer and fewer kilometres on the right.
        assertThat(view.at("/differences").size()).isEqualTo(3);
        assertThat(view.at("/differences/0/fact").asString()).isEqualTo("price");
        assertThat(view.at("/differences/0/better").asString()).isEqualTo("LEFT");
        assertThat(view.at("/differences/0/by").asLong()).isEqualTo(450_000);
        assertThat(view.at("/differences/1/better").asString()).isEqualTo("RIGHT");
        assertThat(view.at("/differences/2/fact").asString()).isEqualTo("mileage");
        assertThat(view.at("/differences/2/by").asLong()).isEqualTo(23_000);

        // Ten visitors open the new pair at once: the model is asked once.
        writer.gate = new CountDownLatch(1);
        List<Callable<String>> starts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String visitor = "203.0.113." + i;
            boolean reversed = i % 2 == 1;
            starts.add(() -> body(start(reversed ? fit : aqua, reversed ? aqua : fit, visitor)).at("/status").asString());
        }
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (var result : pool.invokeAll(starts)) {
                assertThat(result.get()).isEqualTo("GENERATING");
            }
        }
        writer.gate.countDown();
        JsonNode written = until(aqua, fit, "READY");
        assertThat(writer.calls.get()).isEqualTo(1);
        assertThat(written.at("/writeUp/model").asString()).isEqualTo("fake:writer");

        // The same write-up either way round, its sides following the page.
        boolean aquaFirst = aquaId.toString().compareTo(fitId.toString()) < 0;
        JsonNode reversed = compare(fit, aqua);
        assertThat(written.at("/writeUp/content/firstPros/0").asString()).isEqualTo(aquaFirst ? "first-pro" : "second-pro");
        assertThat(reversed.at("/writeUp/content/firstPros/0").asString()).isEqualTo(aquaFirst ? "second-pro" : "first-pro");
        assertThat(written.at("/writeUp/content/verdict").asString()).isEqualTo(aquaFirst ? "FIRST" : "SECOND");
        assertThat(reversed.at("/writeUp/content/verdict").asString()).isEqualTo(aquaFirst ? "SECOND" : "FIRST");

        // Asking again changes nothing; it's among the popular ones now, seen twice (starting it isn't a view).
        assertThat(body(start(aqua, fit, "198.51.100.1")).at("/status").asString()).isEqualTo("READY");
        assertThat(writer.calls.get()).isEqualTo(1);
        mvc.perform(get("/api/v1/compare/popular"))
                .andExpect(jsonPath("$[0].views").value(2));
    }

    @Test
    void aChangedAdIsWrittenAgain() throws Exception {
        Instant at = Instant.parse("2026-10-01T08:00:00Z");
        UUID aquaId = UUID.randomUUID();
        String aqua = car(aquaId, "Aqua", 2017, "6450000", 68_000, at);
        String fit = car(UUID.randomUUID(), "Fit", 2018, "6900000", 45_000, at);
        start(aqua, fit, "203.0.113.20").andExpect(status().isOk());
        until(aqua, fit, "READY");

        // The Aqua's price drops: the write-up is out of date until it's written again.
        publish(aquaId, "cars", "Toyota", "Aqua", 2017, "6200000", 68_000, 1500, List.of("Reverse camera"), "ListingUpdated",
                at.plusSeconds(3600));
        assertThat(compare(aqua, fit).at("/writeUp/status").asString()).isEqualTo("STALE");
        start(aqua, fit, "203.0.113.20").andExpect(jsonPath("$.status").value("GENERATING"));
        until(aqua, fit, "READY");
        assertThat(writer.calls.get()).isEqualTo(2);
    }

    @Test
    void aWriteUpKeepsToTheFacts() throws Exception {
        Instant at = Instant.parse("2026-10-01T08:00:00Z");
        String aqua = car(UUID.randomUUID(), "Aqua", 2017, "6450000", 68_000, at);
        String fit = car(UUID.randomUUID(), "Fit", 2018, "6900000", 45_000, at);

        // A list item with a made-up figure is dropped; the rest stays, numbers from the facts included.
        writer.answer = writeUp("The 2017 car costs Rs 450,000 less, at about 6.45 million.", "Does 25 km a litre");
        start(aqua, fit, "203.0.113.30").andExpect(status().isOk());
        JsonNode kept = until(aqua, fit, "READY").at("/writeUp/content");
        assertThat(kept.at("/summary").asString()).contains("450,000");
        assertThat(kept.toString()).doesNotContain("25 km a litre");

        // A summary with one fails the write-up (after a second try).
        String vitz = car(UUID.randomUUID(), "Vitz", 2016, "5200000", 80_000, at);
        writer.answer = writeUp("It saves Rs 120,000 a year in fuel.", "first-pro");
        start(aqua, vitz, "203.0.113.30").andExpect(status().isOk());
        until(aqua, vitz, "FAILED");
        assertThat(writer.calls.get()).isEqualTo(3);
    }

    @Test
    void onlyRealAdsOfTheSameKind() throws Exception {
        Instant at = Instant.parse("2026-10-01T08:00:00Z");
        String aqua = car(UUID.randomUUID(), "Aqua", 2017, "6450000", 68_000, at);
        String bike = publish(UUID.randomUUID(), "motorcycles", "Bajaj", "Pulsar", 2021, "650000", 12_000, 200, List.of(),
                "ListingPublished", at);
        mvc.perform(get("/api/v1/compare/{left}/{right}", aqua, bike)).andExpect(jsonPath("$.code").value("DIFFERENT_TYPES"));
        mvc.perform(get("/api/v1/compare/{left}/{right}", aqua, aqua)).andExpect(jsonPath("$.code").value("SAME_AD"));
        mvc.perform(get("/api/v1/compare/{left}/{right}", aqua, "no-such-ad")).andExpect(status().isNotFound());
    }

    @Test
    void aSoldVehicleShowsAsNoLongerForSaleWithOthersLikeIt() throws Exception {
        Instant at = Instant.parse("2026-10-01T08:00:00Z");
        UUID soldId = UUID.randomUUID();
        String sold = car(soldId, "Aqua", 2017, "6450000", 68_000, at);
        String fit = car(UUID.randomUUID(), "Fit", 2018, "6900000", 45_000, at);
        car(UUID.randomUUID(), "Aqua", 2016, "6100000", 90_000, at);
        event(soldId, "ListingRemoved", Map.of("adId", soldId), at.plusSeconds(60));

        JsonNode view = compare(sold, fit);
        assertThat(view.at("/left/live").asBoolean()).isFalse();
        assertThat(view.at("/left/title").asString()).isEqualTo("Toyota Aqua 2017");
        assertThat(view.at("/writeUp/status").asString()).isEqualTo("NOT_FOR_SALE");
        assertThat(view.at("/alternatives/0/title").asString()).isEqualTo("Toyota Aqua 2016");
        start(sold, fit, "203.0.113.40").andExpect(jsonPath("$.status").value("NOT_FOR_SALE"));
        assertThat(writer.calls.get()).isZero();
    }

    @Test
    void newWriteUpsAreLimitedPerVisitorAndReportsSendOneBack() throws Exception {
        Instant at = Instant.parse("2026-10-01T08:00:00Z");
        String aqua = car(UUID.randomUUID(), "Aqua", 2017, "6450000", 68_000, at);
        List<String> others = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            others.add(car(UUID.randomUUID(), "Fit", 2010 + i, String.valueOf(5_000_000 + i * 100_000), 40_000 + i, at));
        }
        for (int i = 0; i < 10; i++) {
            start(aqua, others.get(i), "192.0.2.9").andExpect(status().isOk());
        }
        start(aqua, others.get(10), "192.0.2.9").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_COMPARISONS"));
        start(aqua, others.get(10), "192.0.2.10").andExpect(status().isOk());

        // Three readers report a write-up: it's written again next time.
        String fit = others.getFirst();
        until(aqua, fit, "READY");
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/compare/{left}/{right}/report", aqua, fit).with(someone())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"MISLEADING\"}"))
                    .andExpect(status().isAccepted());
        }
        assertThat(compare(aqua, fit).at("/writeUp/status").asString()).isEqualTo("STALE");
        mvc.perform(post("/api/v1/compare/{left}/{right}/report", aqua, fit)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"WRONG\"}"))
                .andExpect(status().isUnauthorized());
    }
}
