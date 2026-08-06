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

import static com.marketwave.notification.infrastructure.messaging.Payloads.decimal;
import static com.marketwave.notification.infrastructure.messaging.Payloads.text;
import static com.marketwave.notification.infrastructure.messaging.Payloads.uuid;

/** Saved-search alerts and wanted-request matches. Events carry everything the notice shows, so nothing is looked up. */
@Component
public class SearchEventsConsumer extends IdempotentEventHandler {

    private final ActivityNotifications notifications;
    private final Freshness freshness;

    public SearchEventsConsumer(EventHandlerSupport support, ActivityNotifications notifications, Freshness freshness) {
        super(support);
        this.notifications = notifications;
        this.freshness = freshness;
    }

    @KafkaListener(topics = Topics.SEARCH_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "notification.search-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if (!freshness.isNews(event)) {
            return;
        }
        JsonNode p = event.payload();
        switch (event.eventType()) {
            case "SavedSearchMatched" -> notifications.savedSearchMatch(uuid(p, "userId"), text(p, "searchName"),
                    text(p, "adSlug"), text(p, "adTitle"), decimal(p, "price"), text(p, "currency"), text(p, "city"),
                    text(p, "coverImageUrl"), event.eventId());
            case "WantedMatched" -> notifications.wantedMatch(uuid(p, "buyerId"), uuid(p, "requestId"),
                    text(p, "requestTitle"), text(p, "adSlug"), text(p, "adTitle"), decimal(p, "price"),
                    text(p, "currency"), text(p, "city"), text(p, "coverImageUrl"), p.path("offered").asBoolean(false),
                    text(p, "message"), event.eventId());
            default -> {
                // Nothing else from search is news for anyone.
            }
        }
    }
}
