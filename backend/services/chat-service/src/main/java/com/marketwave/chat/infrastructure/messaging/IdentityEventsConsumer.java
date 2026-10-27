package com.marketwave.chat.infrastructure.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.marketwave.chat.application.ConversationService;
import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Keeps participants' names in conversations current when they rename themselves. */
@Component
public class IdentityEventsConsumer extends IdempotentEventHandler {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProfileUpdated(UUID userId, String displayName) {
    }

    private final ConversationService conversations;

    public IdentityEventsConsumer(EventHandlerSupport support, ConversationService conversations) {
        super(support);
        this.conversations = conversations;
    }

    @KafkaListener(topics = Topics.IDENTITY_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "chat.identity-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if ("UserProfileUpdated".equals(event.eventType())) {
            ProfileUpdated updated = event.payloadAs(jsonMapper, ProfileUpdated.class);
            conversations.participantRenamed(updated.userId(), updated.displayName());
        }
    }
}
