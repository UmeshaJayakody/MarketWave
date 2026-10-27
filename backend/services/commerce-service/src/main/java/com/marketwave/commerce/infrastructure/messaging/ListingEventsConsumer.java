package com.marketwave.commerce.infrastructure.messaging;

import com.marketwave.commerce.application.SlotService;
import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;

/**
 * listing-service's side of the slot saga, as events: submissions, approvals, and ads that
 * will not go live. (The copy of listings is kept by {@link ListingCopyConsumer}.)
 */
@Component
public class ListingEventsConsumer extends IdempotentEventHandler {

    private static final Logger log = LoggerFactory.getLogger(ListingEventsConsumer.class);
    private static final Set<String> APPROVALS = Set.of("APPROVED", "AUTO_APPROVED");
    /**
     * Slot requests older than this are not answered: on a replay (a new consumer group, or
     * catching up after a long outage) they are long settled. listing-service asks again for
     * any ad that is genuinely still waiting, with a fresh request.
     */
    static final Duration STALE_REQUEST = Duration.ofHours(1);
    /** Removed before going live: a slot may be held for it. */
    private static final Set<String> NOT_YET_LIVE = Set.of("SUBMITTED", "PENDING_REVIEW", "PAYMENT_REQUIRED");

    private final SlotService slots;
    private final Clock clock;

    public ListingEventsConsumer(EventHandlerSupport support, SlotService slots, Clock clock) {
        super(support);
        this.slots = slots;
        this.clock = clock;
    }

    @KafkaListener(topics = Topics.LISTING_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "commerce.listing-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        JsonNode payload = event.payload();
        switch (event.eventType()) {
            case "ListingSubmitted" -> {
                if (event.occurredAt() != null && event.occurredAt().isBefore(clock.instant().minus(STALE_REQUEST))) {
                    log.info("Not answering a stale slot request for ad {} from {}", uuid(payload, "adId"), event.occurredAt());
                    return;
                }
                slots.submitted(uuid(payload, "adId"), uuid(payload, "ownerId"), payload.get("categoryId").asInt(),
                        text(payload, "country"));
            }
            case "ListingPublished" -> {
                if (APPROVALS.contains(text(payload, "cause"))) {
                    slots.published(uuid(payload, "adId"));
                }
            }
            case "ListingRejected" -> slots.abandoned(uuid(payload, "adId"));
            case "ListingRemoved" -> {
                if (NOT_YET_LIVE.contains(text(payload, "previousStatus"))) {
                    slots.abandoned(uuid(payload, "adId"));
                }
            }
            default -> {
                // Updates and unpublishing do not touch slots.
            }
        }
    }

    private static UUID uuid(JsonNode payload, String field) {
        String value = text(payload, field);
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }

    private static String text(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }
}
