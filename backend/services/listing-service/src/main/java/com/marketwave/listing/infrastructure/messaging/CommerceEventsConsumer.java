package com.marketwave.listing.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import com.marketwave.listing.application.SlotCoordinator;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** commerce-service's answers in the slot saga: an ad has a slot, or needs paying for. */
@Component
public class CommerceEventsConsumer extends IdempotentEventHandler {

    private final SlotCoordinator slots;

    public CommerceEventsConsumer(EventHandlerSupport support, SlotCoordinator slots) {
        super(support);
        this.slots = slots;
    }

    @KafkaListener(topics = Topics.COMMERCE_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "listing.commerce-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        switch (event.eventType()) {
            case "SlotReserved" -> slots.slotGranted(UUID.fromString(event.payload().get("adId").asString()));
            case "SlotRejected" -> slots.slotDenied(UUID.fromString(event.payload().get("adId").asString()));
            default -> {
                // Payments, auctions and preorders do not change ads.
            }
        }
    }
}
