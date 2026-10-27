package com.marketwave.search;

import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import com.marketwave.search.application.EmbeddingIndexer;
import com.marketwave.search.infrastructure.messaging.ListingEventsConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Semantic search against real pgvector, with stand-in models: an embedding model that maps
 * words about the same idea to the same direction, and a chat model with canned answers.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class, SemanticSearchIntegrationTest.Models.class})
class SemanticSearchIntegrationTest {

    private static final Instant T0 = Instant.parse("2026-07-23T08:00:00Z");
    static final AtomicBoolean MODELS_DOWN = new AtomicBoolean();

    /** Words about one idea share a dimension; anything else is hashed into the rest, weakly. */
    static final class ConceptEmbeddings implements EmbeddingModel {

        private static final List<Set<String>> CONCEPTS = List.of(
                Set.of("family", "seater", "seats", "minivan", "mpv", "spacious", "kids", "people"),
                Set.of("sporty", "sport", "turbo", "fast", "coupe"),
                Set.of("economical", "efficient", "frugal", "mileage"));

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            if (MODELS_DOWN.get()) {
                throw new IllegalStateException("embedding model down");
            }
            List<Embedding> embeddings = new ArrayList<>();
            for (int i = 0; i < request.getInstructions().size(); i++) {
                embeddings.add(new Embedding(vector(request.getInstructions().get(i)), i));
            }
            return new EmbeddingResponse(embeddings);
        }

        @Override
        public float[] embed(Document document) {
            return embed(document.getText());
        }

        static float[] vector(String text) {
            float[] vector = new float[768];
            for (String word : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
                int concept = -1;
                for (int c = 0; c < CONCEPTS.size(); c++) {
                    if (CONCEPTS.get(c).contains(word)) {
                        concept = c;
                    }
                }
                if (concept >= 0) {
                    vector[concept] += 1f;
                } else if (!word.isEmpty()) {
                    vector[10 + Math.floorMod(word.hashCode(), 700)] += 0.2f;
                }
            }
            double norm = 0;
            for (float value : vector) {
                norm += value * value;
            }
            float scale = norm == 0 ? 1 : (float) (1 / Math.sqrt(norm));
            for (int i = 0; i < vector.length; i++) {
                vector[i] *= scale;
            }
            return vector;
        }
    }

    /** Answers like a model would, for the sentences the test asks about. */
    static final class CannedChat implements ChatModel {

        @Override
        public ChatResponse call(Prompt prompt) {
            if (MODELS_DOWN.get()) {
                throw new IllegalStateException("chat model down");
            }
            String asked = prompt.getUserMessage().getText();
            String answer = asked.startsWith("room for the whole family")
                    ? "{\"bodyType\": \"minivan\", \"fuel\": \"HYBRID\", \"keywords\": \"family\"}"
                    : "{}";
            return new ChatResponse(List.of(new Generation(new AssistantMessage(answer))));
        }
    }

    @TestConfiguration
    static class Models {

        @Bean
        EmbeddingModel conceptEmbeddings() {
            return new ConceptEmbeddings();
        }

        @Bean
        ChatModel cannedChat() {
            return new CannedChat();
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ListingEventsConsumer consumer;
    @Autowired
    private EmbeddingIndexer indexer;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private StringRedisTemplate redis;

    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID noah = UUID.randomUUID();
    private final UUID civic = UUID.randomUUID();
    private final UUID aqua = UUID.randomUUID();
    private final UUID prado = UUID.randomUUID();

    @BeforeEach
    void freshIndex() {
        MODELS_DOWN.set(false);
        jdbc.sql("TRUNCATE ad_documents, saved_search_matches, saved_searches, processed_events, outbox_events").update();
        redis.execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
        publish(ad(noah, "Toyota Noah Si", "toyota", "Toyota", "noah", "Noah", "Minivan / MPV", "minivan", "7450000", "Kandy",
                "Spacious 7 seater, sliding doors, rear AC"), T0);
        publish(ad(civic, "Honda Civic EX turbo", "honda", "Honda", "civic", "Civic", "Sedan", "sedan", "9800000", "Colombo",
                "Sporty and fast, paddle shifters"), T0);
        publish(ad(aqua, "Toyota Aqua G", "toyota", "Toyota", "aqua", "Aqua", "Hatchback", "hatchback", "6750000", "Kandy",
                "Economical and efficient city car"), T0);
        publish(ad(prado, "Toyota Land Cruiser Prado", "toyota", "Toyota", "land-cruiser-prado", "Land Cruiser Prado", "SUV",
                "suv", "32500000", "Kandy", "Seven seats, 4x4, leather"), T0);
    }

    private Map<String, Object> ad(UUID id, String title, String brandSlug, String brand, String modelSlug, String model,
                                   String bodyType, String bodySlug, String price, String city, String description) {
        Map<String, Object> listing = new LinkedHashMap<>();
        listing.put("adId", id);
        listing.put("slug", title.toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + id.toString().substring(0, 6));
        listing.put("ownerId", UUID.randomUUID());
        listing.put("status", "ACTIVE");
        listing.put("title", title);
        listing.put("description", description);
        listing.put("categoryId", 1);
        listing.put("categorySlug", "cars");
        listing.put("categoryName", "Cars");
        listing.put("brandId", brand.length());
        listing.put("brandSlug", brandSlug);
        listing.put("brandName", brand);
        listing.put("modelId", model.length());
        listing.put("modelSlug", modelSlug);
        listing.put("modelName", model);
        listing.put("bodyTypeId", bodySlug.length());
        listing.put("bodyTypeSlug", bodySlug);
        listing.put("bodyTypeName", bodyType);
        listing.put("manufactureYear", 2018);
        listing.put("mileageKm", 60000);
        listing.put("fuelType", "HYBRID");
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

    private void publish(Map<String, Object> listing, Instant at) {
        Map<String, Object> envelope = new HashMap<>();
        envelope.put("eventId", UUID.randomUUID());
        envelope.put("eventType", "ListingPublished");
        envelope.put("aggregateType", "listing");
        envelope.put("aggregateId", listing.get("adId").toString());
        envelope.put("occurredAt", at.toString());
        envelope.put("payload", Map.of("adId", listing.get("adId"), "listing", listing));
        consumer.handle(json.writeValueAsString(envelope));
    }

    private JsonNode search(String query) throws Exception {
        return json.readTree(mvc.perform(get("/api/v1/search/ads?" + query)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private List<String> ids(JsonNode result) {
        List<String> ids = new ArrayList<>();
        result.get("items").forEach(item -> ids.add(item.get("id").asString()));
        return ids;
    }

    private long embedded() {
        return jdbc.sql("SELECT count(*) FROM ad_documents WHERE embedding IS NOT NULL").query(Long.class).single();
    }

    @Test
    void adsAreEmbeddedInTheBackgroundAndFoundByMeaning() throws Exception {
        assertThat(embedded()).isZero();
        // Until then, keywords only: nothing says "family".
        assertThat(ids(search("q=family"))).isEmpty();

        assertThat(indexer.embedPending(2, 10)).isEqualTo(4);
        assertThat(embedded()).isEqualTo(4);
        assertThat(jdbc.sql("SELECT DISTINCT embedding_model FROM ad_documents").query(String.class).single())
                .isEqualTo("ConceptEmbeddings");

        // Nothing says "family", so the ads closest in meaning: the 7-seaters, and nothing unrelated.
        JsonNode results = search("q=family");
        assertThat(results.get("match").asString()).isEqualTo("SEMANTIC");
        assertThat(ids(results)).containsExactlyInAnyOrder(noah.toString(), prado.toString());
        // Gibberish is close to nothing.
        assertThat(ids(search("q=xyzzyq"))).isEmpty();

        // Filters still filter: only SUVs.
        assertThat(ids(search("q=family&body=suv"))).containsExactly(prado.toString());

        // A word that is in an ad finds that ad alone: "turbo" is in the Civic's title.
        JsonNode exact = search("q=turbo");
        assertThat(exact.get("match").asString()).isEqualTo("EXACT");
        assertThat(ids(exact)).containsExactly(civic.toString());

        // Words left from a typed sentence rank by keywords and meaning together.
        JsonNode sentence = search("q=family&smart=1");
        assertThat(sentence.get("match").asString()).isEqualTo("SEMANTIC");
        assertThat(ids(sentence)).containsExactlyInAnyOrder(noah.toString(), prado.toString());

        // Pages continue by offset within the ranked results.
        JsonNode first = search("q=family&smart=1&limit=1");
        assertThat(first.get("nextCursor").isNull()).isFalse();
        JsonNode second = search("q=family&smart=1&limit=1&cursor=" + first.get("nextCursor").asString());
        assertThat(ids(second)).hasSize(1).doesNotContainAnyElementsOf(ids(first));

        // Facet counts follow the filters, not the words.
        mvc.perform(get("/api/v1/search/facets?q=family&smart=1")).andExpect(jsonPath("$.total").value(4));
        mvc.perform(get("/api/v1/search/facets?q=family&match=semantic")).andExpect(jsonPath("$.total").value(4));
    }

    @Test
    void anEditedAdIsEmbeddedAgain() {
        indexer.embedPending(10, 1);
        Map<String, Object> edited = ad(civic, "Honda Civic EX turbo", "honda", "Honda", "civic", "Civic", "Sedan", "sedan",
                "9500000", "Colombo", "Now with a child seat for the kids");
        publish(edited, T0.plusSeconds(60));
        assertThat(embedded()).isEqualTo(3);

        assertThat(indexer.embedPending(10, 1)).isEqualTo(1);
        assertThat(embedded()).isEqualTo(4);
        // A price change alone (same text) keeps the vector.
        edited.put("price", new BigDecimal("9400000"));
        publish(edited, T0.plusSeconds(120));
        assertThat(embedded()).isEqualTo(4);
    }

    @Test
    void whenTheModelIsDownSearchFallsBackToKeywords() throws Exception {
        indexer.embedPending(10, 1);
        MODELS_DOWN.set(true);

        assertThat(search("q=turbo").get("match").asString()).isEqualTo("EXACT");
        assertThat(indexer.embedPending(10, 1)).isZero();

        // A typed sentence whose leftover word matches nothing shows its filters alone.
        JsonNode relaxed = search("q=family&body=suv&smart=1");
        assertThat(relaxed.get("match").asString()).isEqualTo("RELAXED");
        assertThat(ids(relaxed)).containsExactly(prado.toString());
    }

    @Test
    void sentencesAreReadByTheRulesAndTheModel() throws Exception {
        mvc.perform(get("/api/v1/search/understand").param("q", "Family SUV under 8 million near Kandy"))
                .andExpect(jsonPath("$.filters.body").value("suv"))
                .andExpect(jsonPath("$.filters.priceMax").value("8000000"))
                .andExpect(jsonPath("$.filters.near").value("kandy"))
                .andExpect(jsonPath("$.filters.radiusKm").value("25"))
                .andExpect(jsonPath("$.keywords").value("family"))
                .andExpect(jsonPath("$.source").value("RULES"))
                .andExpect(jsonPath("$.queryString").value("body=suv&priceMax=8000000&near=kandy&radiusKm=25&q=family&smart=1"));

        mvc.perform(get("/api/v1/search/understand").param("q", "room for the whole family, toyota, cheap to run"))
                .andExpect(jsonPath("$.filters.brand").value("toyota"))
                .andExpect(jsonPath("$.filters.body").value("minivan"))
                .andExpect(jsonPath("$.filters.fuel").value("hybrid"))
                .andExpect(jsonPath("$.source").value("AI"));
    }
}
