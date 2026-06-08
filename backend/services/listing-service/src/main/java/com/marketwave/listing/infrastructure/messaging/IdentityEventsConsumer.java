package com.marketwave.listing.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import com.marketwave.listing.application.ListingMaintenance;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Reacts to account suspensions: a suspended seller's ads disappear and come back with the account. */
@Component
public class IdentityEventsConsumer extends IdempotentEventHandler {

    private final ListingMaintenance maintenance;

    public IdentityEventsConsumer(EventHandlerSupport support, ListingMaintenance maintenance) {
        super(support);
        this.maintenance = maintenance;
    }

    @KafkaListener(topics = Topics.IDENTITY_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "listing.identity-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        switch (event.eventType()) {
            case "UserSuspended" -> maintenance.ownerSuspended(userId(event));
            case "UserReactivated" -> maintenance.ownerReactivated(userId(event));
            default -> {
                // Other identity events are not relevant to listings.
            }
        }
    }

    private static UUID userId(EventEnvelope event) {
        return UUID.fromString(event.payload().get("userId").asString());
    }
}
