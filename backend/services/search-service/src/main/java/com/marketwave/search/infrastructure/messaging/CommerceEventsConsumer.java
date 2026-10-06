package com.marketwave.search.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import com.marketwave.search.application.port.AdDocumentStore;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

/**
 * Keeps each pre-order's places in the read model, so result cards can say "2 places left"
 * or "Registration closed" without asking commerce-service. Other commerce events are not
 * search's business.
 */
@Component
public class CommerceEventsConsumer extends IdempotentEventHandler {

    private final AdDocumentStore documents;

    public CommerceEventsConsumer(EventHandlerSupport support, AdDocumentStore documents) {
        super(support);
        this.documents = documents;
    }

    @KafkaListener(topics = Topics.COMMERCE_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "search.preorder-capacity";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if (!"PreorderCapacityChanged".equals(event.eventType())) {
            return;
        }
        JsonNode p = event.payload();
        documents.preorderCapacity(UUID.fromString(p.get("adId").asString()), p.get("places").asInt(),
                p.get("registered").asInt(), p.get("open").asBoolean(), event.occurredAt());
    }
}
