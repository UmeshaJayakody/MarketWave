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
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A spec's monthly asking prices, built from listing events as ads go live, change price and leave. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class PriceHistoryIntegrationTest {

    /** Three whole months back, so every event below falls in a known calendar month. */
    private static final YearMonth START = YearMonth.now(ZoneOffset.UTC).minusMonths(3);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingEventsConsumer consumer;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private StringRedisTemplate redis;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void clean() {
        jdbc.sql("TRUNCATE price_observations, wanted_matches, wanted_requests, ad_documents, processed_events, outbox_events")
                .update();
        redis.execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }

    private static Instant day(int monthsAfterStart, int dayOfMonth) {
        // Midnight, so the 1st of this month is never in the future.
        return START.plusMonths(monthsAfterStart).atDay(dayOfMonth).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private void send(String type, UUID id, Map<String, Object> payload, Instant at) {
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("eventId", UUID.randomUUID());
        envelope.put("eventType", type);
        envelope.put("aggregateType", "listing");
        envelope.put("aggregateId", id.toString());
        envelope.put("occurredAt", at.toString());
        envelope.put("payload", payload);
        consumer.handle(json.writeValueAsString(envelope));
    }

    private void live(String type, UUID id, int year, String fuel, String price, Instant at) {
        Map<String, Object> listing = new LinkedHashMap<>();
        listing.put("adId", id);
        listing.put("slug", "aqua-" + id.toString().substring(0, 6));
        listing.put("ownerId", UUID.randomUUID());
        listing.put("title", year + " Toyota Aqua");
        listing.put("categoryId", 1);
        listing.put("categorySlug", "cars");
        listing.put("categoryName", "Cars");
        listing.put("brandId", 1);
        listing.put("brandSlug", "toyota");
        listing.put("brandName", "Toyota");
        listing.put("modelId", 4);
        listing.put("modelSlug", "aqua");
        listing.put("modelName", "Aqua");
        listing.put("manufactureYear", year);
        listing.put("mileageKm", 60_000);
        listing.put("fuelType", fuel);
        listing.put("transmission", "AUTOMATIC");
        listing.put("condition", "USED");
        listing.put("features", List.of());
        listing.put("price", new BigDecimal(price));
        listing.put("currency", "LKR");
        listing.put("negotiable", true);
        listing.put("country", "LK");
        listing.put("city", "Kandy");
        listing.put("imageUrls", List.of());
        listing.put("publishedAt", at.toString());
        send(type, id, Map.of("adId", id, "listing", listing), at);
    }

    @Test
    void averagesEachMonthOverTheAdsOfTheSameSpecThatWereLive() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        // Month 0: one ad at 7.0M. Month 1: it drops to 6.6M mid-month (counts once, at 6.6M) and a
        // second ad joins at 7.2M. Month 2: the first sells; the second is alone. Month 3: a third joins.
        live("ListingPublished", first, 2017, "HYBRID", "7000000", day(0, 5));
        live("ListingUpdated", first, 2017, "HYBRID", "6600000", day(1, 12));
        live("ListingPublished", second, 2017, "HYBRID", "7200000", day(1, 20));
        send("ListingUnpublished", first, Map.of("adId", first), day(1, 28));
        live("ListingPublished", third, 2017, "HYBRID", "6400000", day(3, 1));
        // Not the same spec: another year, and the petrol version. Neither counts.
        live("ListingPublished", UUID.randomUUID(), 2018, "HYBRID", "9900000", day(0, 6));
        live("ListingPublished", UUID.randomUUID(), 2017, "PETROL", "1000000", day(0, 7));

        mvc.perform(get("/api/v1/insights/ads/" + second + "/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicle").value("2017 Toyota Aqua"))
                .andExpect(jsonPath("$.fuelType").value("HYBRID"))
                .andExpect(jsonPath("$.currency").value("LKR"))
                .andExpect(jsonPath("$.adPrice").value(7200000))
                .andExpect(jsonPath("$.adLive").value(true))
                .andExpect(jsonPath("$.months", hasSize(4)))
                .andExpect(jsonPath("$.months[0].month").value(START.toString()))
                .andExpect(jsonPath("$.months[0].average").value(7000000))
                .andExpect(jsonPath("$.months[0].ads").value(1))
                .andExpect(jsonPath("$.months[1].average").value(6900000))
                .andExpect(jsonPath("$.months[1].low").value(6750000))
                .andExpect(jsonPath("$.months[1].high").value(7050000))
                .andExpect(jsonPath("$.months[1].ads").value(2))
                .andExpect(jsonPath("$.months[2].average").value(7200000))
                .andExpect(jsonPath("$.months[2].ads").value(1))
                .andExpect(jsonPath("$.months[3].average").value(6800000))
                .andExpect(jsonPath("$.months[3].ads").value(2));

        // A sold ad keeps its history; an ad search never saw has none.
        mvc.perform(get("/api/v1/insights/ads/" + first + "/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adLive").value(false))
                .andExpect(jsonPath("$.months", hasSize(4)));
        mvc.perform(get("/api/v1/insights/ads/" + UUID.randomUUID() + "/history")).andExpect(status().isNoContent());
    }

    @Test
    void aRepeatedEventDoesNotOpenASecondPeriod() {
        UUID id = UUID.randomUUID();
        live("ListingPublished", id, 2017, "HYBRID", "7000000", day(0, 5));
        live("ListingUpdated", id, 2017, "HYBRID", "7000000", day(0, 9));

        Integer periods = jdbc.sql("SELECT count(*) FROM price_observations WHERE ad_id = :id").param("id", id)
                .query(Integer.class).single();
        org.assertj.core.api.Assertions.assertThat(periods).isEqualTo(1);
    }
}
