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

import java.time.Instant;

import static com.marketwave.notification.infrastructure.messaging.Payloads.text;
import static com.marketwave.notification.infrastructure.messaging.Payloads.uuid;

/** Station owners hear about approvals, bookings and reviews; customers hear the owner's answer. */
@Component
public class StationEventsConsumer extends IdempotentEventHandler {

    private final ActivityNotifications notifications;
    private final Freshness freshness;

    public StationEventsConsumer(EventHandlerSupport support, ActivityNotifications notifications, Freshness freshness) {
        super(support);
        this.notifications = notifications;
        this.freshness = freshness;
    }

    @KafkaListener(topics = Topics.STATION_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "notification.station-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if (!freshness.isNews(event)) {
            return;
        }
        JsonNode p = event.payload();
        switch (event.eventType()) {
            case "StationApproved" -> notifications.stationLive(uuid(p, "ownerId"), text(p, "name"), text(p, "slug"),
                    event.eventId());
            case "StationRejected", "StationSuspended" -> notifications.stationNotShown(uuid(p, "ownerId"),
                    uuid(p, "stationId"), text(p, "name"), text(p, "reason"), "StationSuspended".equals(event.eventType()),
                    event.eventId());
            case "BookingRequested" -> notifications.bookingRequested(uuid(p, "ownerId"), uuid(p, "stationId"),
                    text(p, "stationName"), text(p, "customerName"), text(p, "serviceName"), instant(p, "startsAt"),
                    event.eventId());
            case "BookingAccepted", "BookingDeclined" -> notifications.bookingAnswered(uuid(p, "customerId"),
                    text(p, "stationName"), text(p, "serviceName"), instant(p, "startsAt"), text(p, "message"),
                    "BookingAccepted".equals(event.eventType()), event.eventId());
            case "BookingCancelled" -> notifications.bookingCancelled(uuid(p, "ownerId"), uuid(p, "stationId"),
                    text(p, "stationName"), text(p, "customerName"), instant(p, "startsAt"), event.eventId());
            case "ReviewPosted" -> notifications.stationReviewed(uuid(p, "ownerId"), uuid(p, "stationId"),
                    text(p, "stationName"), text(p, "authorName"), p.path("rating").asInt(), text(p, "comment"),
                    event.eventId());
            default -> {
                // Nothing else from stations is news for anyone.
            }
        }
    }

    private static Instant instant(JsonNode node, String field) {
        return Instant.parse(text(node, field));
    }
}
