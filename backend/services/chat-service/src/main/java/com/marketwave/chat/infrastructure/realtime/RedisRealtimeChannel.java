package com.marketwave.chat.infrastructure.realtime;

import com.marketwave.chat.application.port.RealtimeChannel;
import com.marketwave.chat.application.realtime.Delivery;
import com.marketwave.chat.application.realtime.RealtimeEvent;
import com.marketwave.chat.infrastructure.websocket.WebSocketConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Fan-out between hub instances. A user's WebSocket lives on one instance, but the request
 * that produced the event (or the Kafka consumer that received it) may run on another. So
 * every event is published once to a Redis channel; all instances receive it, and each
 * delivers to the users connected to it (its local SimpUserRegistry) and ignores the rest.
 * <p>
 * Redis pub/sub is fire-and-forget: an instance that is restarting misses events. That is
 * acceptable here because nothing is only realtime: browsers reload state over HTTP when
 * they reconnect.
 */
public class RedisRealtimeChannel implements RealtimeChannel, MessageListener {

    public static final String CHANNEL = "marketwave:realtime";

    private static final Logger log = LoggerFactory.getLogger(RedisRealtimeChannel.class);

    record Envelope(List<Delivery> deliveries, List<Delivery.Broadcast> broadcasts) {
    }

    private final StringRedisTemplate redis;
    private final SimpMessagingTemplate messaging;
    private final SimpUserRegistry users;
    private final JsonMapper json;

    public RedisRealtimeChannel(StringRedisTemplate redis, SimpMessagingTemplate messaging, SimpUserRegistry users,
                                JsonMapper json) {
        this.redis = redis;
        this.messaging = messaging;
        this.users = users;
        this.json = json;
    }

    @Override
    public void deliver(List<Delivery> deliveries) {
        if (!deliveries.isEmpty()) {
            redis.convertAndSend(CHANNEL, json.writeValueAsString(new Envelope(deliveries, List.of())));
        }
    }

    @Override
    public void broadcast(String destination, RealtimeEvent event) {
        redis.convertAndSend(CHANNEL, json.writeValueAsString(
                new Envelope(List.of(), List.of(new Delivery.Broadcast(destination, event)))));
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        Envelope envelope;
        try {
            envelope = json.readValue(new String(message.getBody(), StandardCharsets.UTF_8), Envelope.class);
        } catch (JacksonException e) {
            log.warn("Dropping malformed realtime envelope: {}", e.getOriginalMessage());
            return;
        }
        if (envelope.broadcasts() != null) {
            // Each instance's broker reaches the subscribers it holds.
            envelope.broadcasts().forEach(broadcast -> messaging.convertAndSend(broadcast.destination(),
                    json.writerFor(RealtimeEvent.class).writeValueAsString(broadcast.event())));
        }
        for (Delivery delivery : envelope.deliveries() == null ? List.<Delivery>of() : envelope.deliveries()) {
            String user = delivery.userId().toString();
            if (users.getUser(user) != null) {
                messaging.convertAndSendToUser(user, WebSocketConfiguration.EVENTS_QUEUE,
                        json.writerFor(RealtimeEvent.class).writeValueAsString(delivery.event()));
            }
        }
    }
}
