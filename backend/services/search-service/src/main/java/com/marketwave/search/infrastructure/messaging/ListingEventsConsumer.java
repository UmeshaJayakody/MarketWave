package com.marketwave.search.infrastructure.messaging;

import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.NonRetryableEventException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import com.marketwave.search.application.ListingProjection;
import com.marketwave.search.application.ListingSnapshot;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

/**
 * Projects listing events into the read model. Events for one ad share a partition (keyed by
 * ad ID) so they normally arrive in order; the projection still checks event time, because
 * retries and replays can deliver an older event after a newer one.
 */
@Component
public class ListingEventsConsumer extends IdempotentEventHandler {

    private final ListingProjection projection;

    public ListingEventsConsumer(EventHandlerSupport support, ListingProjection projection) {
        super(support);
        this.projection = projection;
    }

    @KafkaListener(topics = Topics.LISTING_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "search.listing-projector";
    }

    @Override
    protected void apply(EventEnvelope event) {
        switch (event.eventType()) {
            case "ListingPublished" -> projection.published(snapshot(event), event.occurredAt());
            case "ListingUpdated" -> projection.updated(snapshot(event), event.occurredAt());
            case "ListingUnpublished", "ListingRemoved" -> projection.withdrawn(adId(event), event.occurredAt());
            default -> {
                // ListingSubmitted is for commerce (ad slots); nothing to show yet.
            }
        }
    }

    private ListingSnapshot snapshot(EventEnvelope event) {
        JsonNode listing = event.payload().get("listing");
        if (listing == null || listing.isNull()) {
            throw new NonRetryableEventException(event.eventType() + " " + event.eventId() + " has no listing snapshot");
        }
        return jsonMapper.treeToValue(listing, ListingSnapshot.class);
    }

    private static UUID adId(EventEnvelope event) {
        return UUID.fromString(event.payload().get("adId").asString());
    }
}
