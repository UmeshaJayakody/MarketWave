package com.marketwave.chat;

import com.marketwave.chat.application.port.AdCatalog.ChatableAd;
import com.marketwave.commons.test.PostgresTestConfiguration;
import com.marketwave.commons.test.RedisTestConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.CompositeMessageConverter;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The WebSocket hub end to end: real STOMP clients on a running server, events travelling
 * through Redis pub/sub, tokens checked on CONNECT. Access tokens here are "test.{userId}.{name}",
 * read by a stand-in for identity-service's JWKS-backed decoder.
 */
@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class, FakeAdCatalog.Config.class,
        RealtimeIntegrationTest.TestTokens.class})
class RealtimeIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class TestTokens {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                String[] parts = token.split("\\.");
                if (parts.length != 3 || !"test".equals(parts[0])) {
                    throw new BadJwtException("Not a test token");
                }
                Instant now = Instant.now();
                return Jwt.withTokenValue(token).header("alg", "none").subject(parts[1]).claim("name", parts[2])
                        .claim("email", parts[1] + "@example.com").claim("roles", List.of("BUYER"))
                        .claim("email_verified", true).issuedAt(now).expiresAt(now.plusSeconds(900)).build();
            };
        }
    }

    @LocalServerPort
    private int port;
    @Autowired
    private FakeAdCatalog ads;
    @Autowired
    private com.marketwave.chat.infrastructure.messaging.CommerceEventsConsumer commerce;

    private final JsonMapper json = JsonMapper.builder().build();
    private final WebSocketStompClient stomp = new WebSocketStompClient(new StandardWebSocketClient());
    private final List<StompSession> sessions = new ArrayList<>();

    private final UUID buyer = UUID.randomUUID();
    private final UUID seller = UUID.randomUUID();

    RealtimeIntegrationTest() {
        // Events arrive as JSON text; frames we send (typing) are serialized to JSON.
        stomp.setMessageConverter(new CompositeMessageConverter(
                List.of(new StringMessageConverter(), new JacksonJsonMessageConverter())));
    }

    @AfterEach
    void disconnect() {
        sessions.forEach(session -> {
            if (session.isConnected()) {
                session.disconnect();
            }
        });
    }

    private static String token(UUID user, String name) {
        return "test." + user + "." + name;
    }

    /** A connected user, with every event pushed to them collected in a queue. */
    private record Client(StompSession session, BlockingQueue<JsonNode> events) {

        JsonNode next(String type) throws InterruptedException {
            for (int i = 0; i < 10; i++) {
                JsonNode event = events.poll(5, TimeUnit.SECONDS);
                assertThat(event).as("a '%s' event", type).isNotNull();
                if (type.equals(event.get("type").asString())) {
                    return event;
                }
            }
            throw new AssertionError("No '" + type + "' event");
        }
    }

    private CompletableFuture<StompSession> connect(String authorization, StompSessionHandlerAdapter handler) {
        StompHeaders headers = new StompHeaders();
        if (authorization != null) {
            headers.add("Authorization", authorization);
        }
        return stomp.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers, handler);
    }

    private Client connect(UUID user, String name) throws Exception {
        BlockingQueue<JsonNode> events = new LinkedBlockingQueue<>();
        StompSession session = connect("Bearer " + token(user, name), new StompSessionHandlerAdapter() {
        }).get(5, TimeUnit.SECONDS);
        sessions.add(session);
        session.subscribe("/user/queue/events", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                events.add(json.readTree((String) payload));
            }
        });
        Thread.sleep(300); // let the subscription register before events are sent
        return new Client(session, events);
    }

    private JsonNode post(UUID user, String name, String path, Object body) {
        RestClient.RequestBodySpec request = RestClient.create("http://localhost:" + port).post().uri(path)
                .header("Authorization", "Bearer " + token(user, name));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        String response = request.retrieve().body(String.class);
        return response == null ? null : json.readTree(response);
    }

    record Start(UUID adId, String body, UUID clientMessageId) {
    }

    @Test
    void messagesTypingAndReadReceiptsArriveLive() throws Exception {
        ChatableAd ad = ads.add(seller);
        Client kamal = connect(seller, "Kamal");
        Client nimal = connect(buyer, "Nimal");

        // The buyer writes: the seller's browser gets the message with its unread count.
        JsonNode started = post(buyer, "Nimal", "/api/v1/chat/conversations",
                new Start(ad.id(), "Is the Aqua still available?", UUID.randomUUID()));
        String conversationId = started.at("/conversation/id").asString();
        assertThat(started.at("/conversation/otherConnected").asBoolean()).isTrue();

        JsonNode message = kamal.next("message");
        assertThat(message.at("/conversationId").asString()).isEqualTo(conversationId);
        assertThat(message.at("/message/body").asString()).isEqualTo("Is the Aqua still available?");
        assertThat(message.at("/unread").asInt()).isEqualTo(1);
        // ...and the buyer's other tabs get their own copy.
        assertThat(nimal.next("message").at("/message/seq").asLong()).isEqualTo(1);

        // The seller starts typing: only the buyer hears about it.
        kamal.session().send("/app/typing", Map.of("conversationId", conversationId));
        JsonNode typed = nimal.next("typing");
        assertThat(typed.at("/userId").asString()).isEqualTo(seller.toString());

        // The seller reads it: the buyer sees "Seen".
        post(seller, "Kamal", "/api/v1/chat/conversations/" + conversationId + "/read", null);
        JsonNode read = nimal.next("read");
        assertThat(read.at("/readerId").asString()).isEqualTo(seller.toString());
        assertThat(read.at("/readSeq").asLong()).isEqualTo(1);
    }

    @Test
    void auctionWatchersSeeBidsAsTheyHappen() throws Exception {
        Client watcher = connect(buyer, "Nimal");
        UUID auctionId = UUID.randomUUID();
        BlockingQueue<JsonNode> frames = new LinkedBlockingQueue<>();
        watcher.session().subscribe("/topic/auctions/" + auctionId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                frames.add(json.readTree((String) payload));
            }
        });
        Thread.sleep(300);

        // commerce-service's event, as Kafka delivers it to one hub instance; Redis fans it out.
        commerce.handle(json.writeValueAsString(Map.of("eventId", UUID.randomUUID(), "eventType", "BidPlaced",
                "aggregateType", "auction", "aggregateId", auctionId.toString(), "occurredAt", Instant.now().toString(),
                "payload", Map.of("auctionId", auctionId, "amount", 1050000, "currency", "LKR", "bidCount", 2,
                        "bidderName", "S***l", "endsAt", "2026-07-11T10:00:00Z"))));

        JsonNode bid = frames.poll(5, TimeUnit.SECONDS);
        assertThat(bid).isNotNull();
        assertThat(bid.get("type").asString()).isEqualTo("bid");
        assertThat(bid.get("amount").decimalValue()).isEqualByComparingTo("1050000");
        assertThat(bid.get("leader").asString()).isEqualTo("S***l");
    }

    @Test
    void connectionsNeedAValidToken() {
        assertThatThrownBy(() -> connect(null, new StompSessionHandlerAdapter() {
        }).get(5, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class);
        assertThatThrownBy(() -> connect("Bearer forged", new StompSessionHandlerAdapter() {
        }).get(5, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class);
    }

    @Test
    void nobodyCanSubscribeOutsideTheirOwnQueue() throws Exception {
        CompletableFuture<String> error = new CompletableFuture<>();
        StompSession session = connect("Bearer " + token(buyer, "Nimal"), new StompSessionHandlerAdapter() {
            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                error.complete(headers.getFirst("message"));
            }

            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }
        }).get(5, TimeUnit.SECONDS);
        sessions.add(session);

        session.subscribe("/queue/events-user" + UUID.randomUUID(), new StompSessionHandlerAdapter() {
        });
        assertThat(error.get(5, TimeUnit.SECONDS)).isNotBlank();
    }
}
