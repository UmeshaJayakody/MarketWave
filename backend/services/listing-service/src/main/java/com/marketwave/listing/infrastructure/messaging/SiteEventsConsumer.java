package com.marketwave.listing.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import com.marketwave.listing.application.StoreProjection;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

/** Keeps the local store directory in step with site-service. */
@Component
public class SiteEventsConsumer extends IdempotentEventHandler {

    private final StoreProjection stores;

    public SiteEventsConsumer(EventHandlerSupport support, StoreProjection stores) {
        super(support);
        this.stores = stores;
    }

    @KafkaListener(topics = Topics.SITE_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "listing.site-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        JsonNode payload = event.payload();
        switch (event.eventType()) {
            case "StoreCreated" -> stores.storeCreated(uuid(payload, "storeId"), text(payload, "handle"),
                    text(payload, "name"), uuid(payload, "ownerId"), text(payload, "city"));
            case "StoreUpdated" -> stores.storeUpdated(uuid(payload, "storeId"), text(payload, "handle"),
                    text(payload, "name"), text(payload, "logoUrl"), text(payload, "city"));
            default -> {
                // SitePublished and others concern the website only.
            }
        }
    }

    private static UUID uuid(JsonNode payload, String field) {
        return UUID.fromString(payload.get(field).asString());
    }

    private static String text(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }
}
