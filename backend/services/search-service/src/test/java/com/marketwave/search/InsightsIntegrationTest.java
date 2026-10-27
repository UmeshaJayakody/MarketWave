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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Price estimates from comparable ads in the read model. */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class InsightsIntegrationTest {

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
        jdbc.sql("TRUNCATE wanted_matches, wanted_requests, ad_documents, processed_events, outbox_events").update();
        redis.execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }

    private UUID publish(String model, String modelSlug, int year, String price, int mileage) {
        UUID id = UUID.randomUUID();
        Map<String, Object> listing = new LinkedHashMap<>();
        listing.put("adId", id);
        listing.put("slug", modelSlug + "-" + id.toString().substring(0, 6));
        listing.put("ownerId", UUID.randomUUID());
        listing.put("status", "ACTIVE");
        listing.put("title", "Toyota " + model + " " + year);
        listing.put("categoryId", 1);
        listing.put("categorySlug", "cars");
        listing.put("categoryName", "Cars");
        listing.put("brandId", 1);
        listing.put("brandSlug", "toyota");
        listing.put("brandName", "Toyota");
        listing.put("modelId", modelSlug.length());
        listing.put("modelSlug", modelSlug);
        listing.put("modelName", model);
        listing.put("bodyTypeId", 2);
        listing.put("bodyTypeSlug", "hatchback");
        listing.put("bodyTypeName", "Hatchback");
        listing.put("manufactureYear", year);
        listing.put("mileageKm", mileage);
        listing.put("fuelType", "HYBRID");
        listing.put("transmission", "AUTOMATIC");
        listing.put("condition", "USED");
        listing.put("features", List.of());
        listing.put("price", new BigDecimal(price));
        listing.put("currency", "LKR");
        listing.put("negotiable", true);
        listing.put("country", "LK");
        listing.put("city", "Kandy");
        listing.put("imageUrls", List.of());
        listing.put("publishedAt", Instant.now().toString());
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("eventId", UUID.randomUUID());
        envelope.put("eventType", "ListingPublished");
        envelope.put("aggregateType", "listing");
        envelope.put("aggregateId", id.toString());
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("payload", Map.of("adId", id, "listing", listing));
        consumer.handle(json.writeValueAsString(envelope));
        return id;
    }

    @Test
    void estimatesFromTheClosestComparablesAndJudgesAsks() throws Exception {
        for (String price : List.of("6500000", "6700000", "6800000", "6900000", "7000000", "7100000", "6600000", "6750000")) {
            publish("Aqua", "aqua", 2017, price, 60_000);
        }
        UUID bargain = publish("Aqua", "aqua", 2017, "5600000", 60_000);
        UUID dear = publish("Aqua", "aqua", 2017, "8500000", 60_000);

        mvc.perform(get("/api/v1/insights/price").param("brand", "toyota").param("model", "aqua").param("year", "2017")
                        .param("mileageKm", "60000").param("fuel", "hybrid"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimate").value(6780000))
                .andExpect(jsonPath("$.comparables").value(10))
                .andExpect(jsonPath("$.confidence").value("HIGH"))
                .andExpect(jsonPath("$.basis").value("10 Toyota Aqua ads from 2016 to 2018"))
                .andExpect(jsonPath("$.currency").value("LKR"));

        // A year newer is worth more; without a model, the make and body type stand in.
        mvc.perform(get("/api/v1/insights/price").param("brand", "toyota").param("model", "aqua").param("year", "2018"))
                .andExpect(jsonPath("$.estimate").value(7280000));
        mvc.perform(get("/api/v1/insights/price").param("brand", "toyota").param("body", "hatchback").param("year", "2017"))
                .andExpect(jsonPath("$.confidence").value("LOW"))
                .andExpect(jsonPath("$.basis").value("10 Toyota hatchback ads from 2015 to 2019"));
        mvc.perform(get("/api/v1/insights/price").param("brand", "toyota").param("model", "prius").param("year", "2017"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/insights/price").param("brand", "toyota").param("year", "2017"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/insights/ads/" + bargain))
                .andExpect(jsonPath("$.verdict").value("BELOW"))
                .andExpect(jsonPath("$.differencePercent").value(-18));
        mvc.perform(get("/api/v1/insights/ads/" + dear)).andExpect(jsonPath("$.verdict").value("ABOVE"));
        mvc.perform(get("/api/v1/insights/ads/" + UUID.randomUUID())).andExpect(status().isNoContent());
    }
}
