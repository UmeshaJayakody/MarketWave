package com.marketwave.notification.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import com.marketwave.notification.application.ActivityNotifications;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import static com.marketwave.notification.infrastructure.messaging.Payloads.bool;
import static com.marketwave.notification.infrastructure.messaging.Payloads.text;
import static com.marketwave.notification.infrastructure.messaging.Payloads.uuid;

/** Emails people about messages that arrived while they were away. */
@Component
public class ChatEventsConsumer extends IdempotentEventHandler {

    private final ActivityNotifications notifications;
    private final Freshness freshness;

    public ChatEventsConsumer(EventHandlerSupport support, ActivityNotifications notifications, Freshness freshness) {
        super(support);
        this.notifications = notifications;
        this.freshness = freshness;
    }

    @KafkaListener(topics = Topics.CHAT_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "notification.chat-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if (!freshness.isNews(event)) {
            return;
        }
        if ("MessageSent".equals(event.eventType())) {
            JsonNode p = event.payload();
            notifications.newMessage(uuid(p, "recipientId"), uuid(p, "conversationId"), text(p, "senderName"),
                    text(p, "adTitle"), text(p, "preview"), bool(p, "recipientConnected"), event.eventId());
        }
    }
}
