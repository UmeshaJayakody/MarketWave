package com.marketwave.chat.infrastructure.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.marketwave.chat.application.NotificationRelay;
import com.marketwave.chat.application.realtime.RealtimeEvent;
import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/** New in-app notifications, pushed to the recipient's open browsers (bell badge and toast). */
@Component
public class NotificationEventsConsumer extends IdempotentEventHandler {

    /** The fields this consumer reads from notification-service's event (tolerant reader). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record NotificationCreated(UUID notificationId, UUID userId, String category, String title, String body,
                               String link, String imageUrl, Instant createdAt) {
    }

    private final NotificationRelay relay;

    public NotificationEventsConsumer(EventHandlerSupport support, NotificationRelay relay) {
        super(support);
        this.relay = relay;
    }

    @KafkaListener(topics = Topics.NOTIFICATION_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "chat.notification-relay";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if ("NotificationCreated".equals(event.eventType())) {
            NotificationCreated created = event.payloadAs(jsonMapper, NotificationCreated.class);
            relay.relay(created.userId(), new RealtimeEvent.NotificationReceived(created.notificationId(),
                    created.category(), created.title(), created.body(), created.link(), created.imageUrl(),
                    created.createdAt()));
        }
    }
}
