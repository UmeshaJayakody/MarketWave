package com.marketwave.assistant;

import com.marketwave.assistant.application.KnowledgeService;
import com.marketwave.assistant.application.port.AnswerModel;
import com.marketwave.assistant.application.port.Lookups;
import com.marketwave.assistant.domain.AnswerPart;
import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.domain.Topic;
import com.marketwave.assistant.domain.Turn;
import com.marketwave.assistant.infrastructure.messaging.SiteEventsConsumer;
import com.marketwave.commons.test.IntegrationTest;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The assistant against real Postgres (pgvector) and Redis, with stand-ins for the model and the
 * vehicle search: answers stream as events and are kept with the chat, chats belong to whoever
 * started them, the daily limit, offline answers from search and help, and guides kept up to
 * date from site-service's events.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class, AssistantIntegrationTest.Fakes.class})
@TestPropertySource(properties = "marketwave.assistant.anonymous-per-day=3")
class AssistantIntegrationTest {

    /** Stands in for the model: answers with {@link #parts}, remembers the last prompt, or is "not configured". */
    static final class FakeModel implements AnswerModel {
        volatile boolean available = true;
        volatile List<AnswerPart> parts = List.of();
        volatile Prompt last;

        @Override
        public boolean available() {
            return available;
        }

        @Override
        public String id() {
            return "fake:model";
        }

        @Override
        public Flux<AnswerPart> answer(Prompt prompt, Supplier<Flux<AnswerPart>> offline) {
            last = prompt;
            return Flux.fromIterable(parts);
        }
    }

    @TestConfiguration
    static class Fakes {
        @Bean
        @Primary
        FakeModel fakeModel() {
            return new FakeModel();
        }

        /** Stands in for the lookups without a model: a question naming an Aqua finds one; anything else is for the help. */
        @Bean
        @Primary
        Lookups fakeLookups() {
            return (question, asker) -> question.toLowerCase().contains("aqua")
                    ? new Lookups.Found(Topic.VEHICLES, "vehicles for sale: Toyota Aqua", List.of(AQUA))
                    : new Lookups.Found(Topic.HELP, null, List.of());
        }
    }

    private static final Card.Vehicles AQUA = new Card.Vehicles(null, List.of(new Card.Vehicle("2018-toyota-aqua-a1b2c3",
            "2018 Toyota Aqua", new BigDecimal("6750000"), "LKR", 2018, 48000, "Kandy", null, false)), "/vehicles?q=aqua");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private FakeModel model;
    @Autowired
    private KnowledgeService knowledge;
    @Autowired
    private SiteEventsConsumer siteEvents;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private StringRedisTemplate redis;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void clean() {
        jdbc.sql("TRUNCATE assistant_conversations CASCADE").update();
        jdbc.sql("TRUNCATE knowledge_chunks").update();
        redis.getConnectionFactory().getConnection().serverCommands().flushAll();
        model.available = true;
        model.parts = List.of(new AnswerPart.Looked("searchVehicles"), new AnswerPart.Found(AQUA),
                new AnswerPart.Text("The [2018 Toyota Aqua](/ads/2018-toyota-aqua-a1b2c3) "), new AnswerPart.Text("is Rs 6,750,000."),
                new AnswerPart.Usage(1200, 40));
    }

    record Event(String name, JsonNode data) {
    }

    private List<Event> ask(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult started = mvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        String body = mvc.perform(asyncDispatch(started)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Event> events = new ArrayList<>();
        for (String block : body.split("\n\n")) {
            String name = null;
            StringBuilder data = new StringBuilder();
            for (String line : block.split("\n")) {
                if (line.startsWith("event:")) {
                    name = line.substring(6).strip();
                } else if (line.startsWith("data:")) {
                    data.append(line.substring(5));
                }
            }
            if (name != null) {
                events.add(new Event(name, json.readTree(data.toString())));
            }
        }
        return events;
    }

    private static MockHttpServletRequestBuilder question(String text, UUID conversationId, String visitor, String address) {
        String body = conversationId == null ? "{\"question\":\"%s\"}".formatted(text)
                : "{\"question\":\"%s\",\"conversationId\":\"%s\"}".formatted(text, conversationId);
        MockHttpServletRequestBuilder request = post("/api/v1/assistant/messages").contentType(MediaType.APPLICATION_JSON)
                .content(body).header("X-MarketWave-Client", address);
        return visitor == null ? request : request.header("X-Assistant-Visitor", visitor);
    }

    private static RequestPostProcessor user(UUID id) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("email", id + "@example.com").claim("name", "Malsha Herath")
                        .claim("roles", List.of("BUYER")).claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority("ROLE_BUYER"));
    }

    @Test
    void anAnswerStreamsAndIsKeptWithTheChat() throws Exception {
        String visitor = UUID.randomUUID().toString();
        List<Event> events = ask(question("Any Toyota Aqua under 7 million?", null, visitor, "203.0.113.5"));

        assertThat(events).extracting(Event::name).containsExactly("conversation", "card", "text", "text", "done");
        UUID chat = UUID.fromString(events.getFirst().data().get("id").asString());
        assertThat(events.getFirst().data().get("title").asString()).isEqualTo("Any Toyota Aqua under 7 million?");
        assertThat(events.get(1).data().get("kind").asString()).isEqualTo("vehicles");
        assertThat(events.get(1).data().at("/items/0/slug").asString()).isEqualTo("2018-toyota-aqua-a1b2c3");
        assertThat(events.getLast().data().get("offline").asBoolean()).isFalse();
        assertThat(events.getLast().data().get("remainingToday").asInt()).isEqualTo(2);

        // The model was told who's asking (not signed in), and today's date.
        assertThat(model.last.system()).contains("isn't signed in").contains("Today is");

        // Kept: the question, then the answer with its card, what it used and what it cost.
        assertThat(jdbc.sql("SELECT role || ':' || content FROM assistant_messages WHERE conversation_id = :id ORDER BY created_at")
                .param("id", chat).query(String.class).list())
                .containsExactly("USER:Any Toyota Aqua under 7 million?",
                        "ASSISTANT:The [2018 Toyota Aqua](/ads/2018-toyota-aqua-a1b2c3) is Rs 6,750,000.");
        assertThat(jdbc.sql("""
                        SELECT cards->0->>'kind' || ' ' || array_to_string(tools, ',') || ' ' || model || ' ' || prompt_tokens
                        FROM assistant_messages WHERE conversation_id = :id AND role = 'ASSISTANT'""")
                .param("id", chat).query(String.class).single()).isEqualTo("vehicles searchVehicles fake:model 1200");

        // The same browser continues the chat, and the model reads it again.
        ask(question("And a newer one?", chat, visitor, "203.0.113.5"));
        assertThat(model.last.history()).extracting(Turn::role).containsExactly(Turn.Role.USER, Turn.Role.ASSISTANT);
        assertThat(model.last.question()).isEqualTo("And a newer one?");

        // Another browser can't.
        mvc.perform(question("Me too", chat, UUID.randomUUID().toString(), "203.0.113.6"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anAccountsChatsAreKeptListedAndDeleted() throws Exception {
        UUID malsha = UUID.randomUUID();
        List<Event> events = ask(question("Where is my pre-order?", null, null, "203.0.113.7").with(user(malsha)));
        UUID chat = UUID.fromString(events.getFirst().data().get("id").asString());
        assertThat(model.last.system()).contains("signed in as Malsha");
        assertThat(model.last.asker().isSignedIn()).isTrue();

        mvc.perform(get("/api/v1/assistant/conversations").with(user(malsha)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(chat.toString()))
                .andExpect(jsonPath("$[0].title").value("Where is my pre-order?"));
        mvc.perform(get("/api/v1/assistant/conversations/{id}", chat).with(user(malsha)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[1].role").value("ASSISTANT"))
                .andExpect(jsonPath("$.messages[1].cards[0].kind").value("vehicles"));

        // Someone else's chat doesn't exist for them; nobody lists chats without signing in.
        mvc.perform(get("/api/v1/assistant/conversations/{id}", chat).with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/assistant/conversations")).andExpect(status().isUnauthorized());

        mvc.perform(delete("/api/v1/assistant/conversations/{id}", chat).with(user(malsha))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/assistant/conversations").with(user(malsha))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void questionsAreLimitedPerDayByAddress() throws Exception {
        for (int i = 0; i < 3; i++) {
            ask(question("Question " + i, null, UUID.randomUUID().toString(), "198.51.100.9"));
        }
        // A new browser id doesn't help: the address counts.
        mvc.perform(question("One more", null, UUID.randomUUID().toString(), "198.51.100.9"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_QUESTIONS"));
        mvc.perform(get("/api/v1/assistant/status").header("X-MarketWave-Client", "198.51.100.9"))
                .andExpect(jsonPath("$.remainingToday").value(0))
                .andExpect(jsonPath("$.perDay").value(3));

        // Someone else is fine; an account has its own, larger allowance.
        ask(question("Hello", null, UUID.randomUUID().toString(), "198.51.100.10"));
        ask(question("Hello", null, null, "198.51.100.9").with(user(UUID.randomUUID())));
    }

    @Test
    void badQuestionsAreRefusedBeforeAnythingStreams() throws Exception {
        mvc.perform(question("   ", null, UUID.randomUUID().toString(), "203.0.113.8")).andExpect(status().isBadRequest());
        mvc.perform(question("x".repeat(1001), null, UUID.randomUUID().toString(), "203.0.113.8"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("QUESTION_TOO_LONG"));
    }

    @Test
    void withoutAModelAQuestionForTheHelpIsAnsweredFromIt() throws Exception {
        model.available = false;
        knowledge.syncHelp();

        List<Event> events = ask(question("When do free ads reset?", null, UUID.randomUUID().toString(), "203.0.113.9"));

        assertThat(events.getLast().name()).isEqualTo("done");
        assertThat(events.getLast().data().get("offline").asBoolean()).isTrue();
        assertThat(text(events)).contains("can't answer in my own words").contains("1st");
        assertThat(cards(events)).containsExactly("reading");
        assertThat(jdbc.sql("SELECT model FROM assistant_messages WHERE role = 'ASSISTANT'").query(String.class).single())
                .isEqualTo("offline");
        mvc.perform(get("/api/v1/assistant/status").header("X-MarketWave-Client", "203.0.113.9"))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void withoutAModelWhatTheQuestionIsAboutIsLookedUpAndNothingElse() throws Exception {
        model.available = false;
        knowledge.syncHelp();

        List<Event> events = ask(question("Any Toyota Aqua under 7 million?", null, UUID.randomUUID().toString(), "203.0.113.10"));

        assertThat(text(events)).contains("here are vehicles for sale: Toyota Aqua");
        // Found what was asked for: no help pages beside it.
        assertThat(cards(events)).containsExactly("vehicles");
    }

    @Test
    void helpIsFoundByMostOfTheQuestionsWordsNotOne() {
        knowledge.syncHelp();

        assertThat(knowledge.search("Find an EV charging station in Colombo", 3))
                .extracting(match -> match.href()).containsExactly("/stations");
        // Prices, and posting an ad (its "Free ads and slots" part): both answer it; stations don't.
        assertThat(knowledge.search("How do free ads and ad slots work?", 3))
                .extracting(match -> match.href()).contains("/pricing").doesNotContain("/stations", "/rentals", "/trips");
        assertThat(knowledge.search("Colombo", 3)).isEmpty();
    }

    private static String text(List<Event> events) {
        return events.stream().filter(e -> e.name().equals("text")).map(e -> e.data().get("text").asString())
                .reduce("", String::concat);
    }

    private static List<String> cards(List<Event> events) {
        return events.stream().filter(e -> e.name().equals("card")).map(e -> e.data().get("kind").asString()).toList();
    }

    @Test
    void aModelThatSaysNothingGetsTheOfflineAnswerInstead() throws Exception {
        knowledge.syncHelp();
        model.parts = List.of(new AnswerPart.Usage(900, 0));

        List<Event> events = ask(question("Any Aqua? And when do free ads reset?", null, UUID.randomUUID().toString(),
                "203.0.113.11"));

        assertThat(events.getLast().data().get("offline").asBoolean()).isTrue();
        assertThat(events).extracting(Event::name).contains("text", "card");
    }

    @Test
    void guidesFollowSiteServicesEvents() throws Exception {
        UUID guideId = UUID.randomUUID();
        siteEvents.handle(envelope("GuidePublished", guideId, Map.of("guideId", guideId.toString(), "slug", "buying-a-used-aqua",
                "title", "Buying a used Toyota Aqua", "excerpt", "What to check before you buy.",
                "body", "## The hybrid battery\n\nAsk for the battery health report from a Toyota agent.")));

        assertThat(knowledge.search("aqua battery health", 3)).singleElement()
                .satisfies(match -> {
                    assertThat(match.href()).isEqualTo("/guides/buying-a-used-aqua");
                    assertThat(match.heading()).isEqualTo("The hybrid battery");
                });

        siteEvents.handle(envelope("GuideWithdrawn", guideId, Map.of("guideId", guideId.toString(), "slug", "buying-a-used-aqua")));
        assertThat(knowledge.search("aqua battery health", 3)).isEmpty();
    }

    @Test
    void syncingTheSameHelpAgainKeepsItsVectors() {
        knowledge.syncHelp();
        int pieces = jdbc.sql("SELECT count(*) FROM knowledge_chunks WHERE source = 'HELP'").query(Integer.class).single();
        assertThat(pieces).isGreaterThan(13);
        jdbc.sql("UPDATE knowledge_chunks SET embedding = array_fill(0.1, ARRAY[768])::vector, embedding_model = 'fake'").update();

        knowledge.syncHelp();
        assertThat(jdbc.sql("SELECT count(*) FROM knowledge_chunks WHERE embedding IS NULL").query(Integer.class).single()).isZero();
    }

    private String envelope(String type, UUID aggregate, Map<String, Object> payload) {
        return json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", type, "aggregateType", "guide",
                "aggregateId", aggregate.toString(), "occurredAt", Instant.now().toString(), "payload", payload));
    }
}
