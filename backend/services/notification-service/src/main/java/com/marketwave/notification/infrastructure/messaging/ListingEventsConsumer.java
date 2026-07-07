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

import java.util.Set;

import static com.marketwave.notification.infrastructure.messaging.Payloads.bool;
import static com.marketwave.notification.infrastructure.messaging.Payloads.text;
import static com.marketwave.notification.infrastructure.messaging.Payloads.uuid;

/** Tells sellers what happened to their ads. Routine changes they made themselves are not news. */
@Component
public class ListingEventsConsumer extends IdempotentEventHandler {

    /** Went live because someone (or the automatic check) approved it, not because the seller resumed it. */
    private static final Set<String> APPROVALS = Set.of("APPROVED", "AUTO_APPROVED");

    private final ActivityNotifications notifications;
    private final Freshness freshness;

    public ListingEventsConsumer(EventHandlerSupport support, ActivityNotifications notifications, Freshness freshness) {
        super(support);
        this.notifications = notifications;
        this.freshness = freshness;
    }

    @KafkaListener(topics = Topics.LISTING_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "notification.listing-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if (!freshness.isNews(event)) {
            return;
        }
        JsonNode payload = event.payload();
        switch (event.eventType()) {
            case "ListingPublished" -> {
                if (APPROVALS.contains(text(payload, "cause"))) {
                    JsonNode listing = payload.get("listing");
                    notifications.adLive(uuid(listing, "ownerId"), text(listing, "title"), text(listing, "slug"),
                            text(listing, "coverImageUrl"), event.eventId());
                }
            }
            case "ListingRejected" -> notifications.adRejected(uuid(payload, "ownerId"), uuid(payload, "adId"),
                    text(payload, "title"), text(payload, "reason"), event.eventId());
            case "ListingUnpublished" -> {
                if ("EXPIRED".equals(text(payload, "status")) && uuid(payload, "ownerId") != null) {
                    notifications.adExpired(uuid(payload, "ownerId"), uuid(payload, "adId"), text(payload, "title"),
                            event.eventId());
                }
            }
            case "ListingRemoved" -> {
                if (bool(payload, "byModerator")) {
                    notifications.adTakenDown(uuid(payload, "ownerId"), text(payload, "title"), text(payload, "reason"),
                            event.eventId());
                }
            }
            default -> {
                // Submitted and Updated are not news for anyone.
            }
        }
    }
}
