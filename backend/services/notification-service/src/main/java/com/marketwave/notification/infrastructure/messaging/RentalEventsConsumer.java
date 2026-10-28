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

import java.time.LocalDate;

import static com.marketwave.notification.infrastructure.messaging.Payloads.decimal;
import static com.marketwave.notification.infrastructure.messaging.Payloads.text;
import static com.marketwave.notification.infrastructure.messaging.Payloads.uuid;

/**
 * Rental owners hear about approvals, requests, cancellations and reviews; renters hear the owner's
 * answers. The trip planner's events come on the same topic: operators hear about their buses and
 * travellers' requests, travellers about the operators' prices.
 */
@Component
public class RentalEventsConsumer extends IdempotentEventHandler {

    private final ActivityNotifications notifications;
    private final Freshness freshness;

    public RentalEventsConsumer(EventHandlerSupport support, ActivityNotifications notifications, Freshness freshness) {
        super(support);
        this.notifications = notifications;
        this.freshness = freshness;
    }

    @KafkaListener(topics = Topics.RENTAL_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "notification.rental-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if (!freshness.isNews(event)) {
            return;
        }
        JsonNode p = event.payload();
        switch (event.eventType()) {
            case "VehicleApproved" -> notifications.rentalLive(uuid(p, "ownerId"), text(p, "title"), text(p, "slug"),
                    event.eventId());
            case "VehicleRejected", "VehicleSuspended" -> notifications.rentalNotShown(uuid(p, "ownerId"),
                    uuid(p, "vehicleId"), text(p, "title"), text(p, "reason"), "VehicleSuspended".equals(event.eventType()),
                    event.eventId());
            case "RentalRequested" -> notifications.rentalRequested(uuid(p, "ownerId"), text(p, "title"),
                    text(p, "renterName"), day(p, "startsOn"), day(p, "endsOn"), p.path("withDriver").asBoolean(false),
                    decimal(p, "total"), event.eventId());
            case "RentalAccepted", "RentalDeclined" -> notifications.rentalAnswered(uuid(p, "renterId"), text(p, "title"),
                    day(p, "startsOn"), day(p, "endsOn"), text(p, "message"), decimal(p, "deposit"),
                    "RentalAccepted".equals(event.eventType()), event.eventId());
            case "RentalCancelled" -> notifications.rentalCancelled(uuid(p, "ownerId"), text(p, "title"),
                    text(p, "renterName"), day(p, "startsOn"), day(p, "endsOn"), event.eventId());
            case "RentalCompleted" -> notifications.rentalCompleted(uuid(p, "renterId"), text(p, "title"), event.eventId());
            case "DepositRecorded" -> notifications.rentalDeposit(uuid(p, "renterId"), text(p, "title"), decimal(p, "amount"),
                    text(p, "paidOn"), event.eventId());
            case "RentalReviewPosted" -> notifications.rentalReviewed(uuid(p, "ownerId"), text(p, "title"),
                    text(p, "authorName"), p.path("rating").asInt(), text(p, "comment"), event.eventId());
            case "TripBusApproved" -> notifications.tripBusLive(uuid(p, "ownerId"), text(p, "name"), text(p, "slug"),
                    event.eventId());
            case "TripBusRejected" -> notifications.tripBusNotShown(uuid(p, "ownerId"), uuid(p, "busId"), text(p, "name"),
                    text(p, "reason"), p.path("suspended").asBoolean(false), event.eventId());
            case "TripRequested" -> notifications.tripRequested(uuid(p, "ownerId"), uuid(p, "requestId"), text(p, "busName"),
                    text(p, "travellerName"), text(p, "tripTitle"), day(p, "startsOn"), day(p, "endsOn"),
                    p.path("groupSize").asInt(), p.path("distanceKm").asInt(), event.eventId());
            case "TripQuoted" -> notifications.tripQuoted(uuid(p, "travellerId"), uuid(p, "tripId"), text(p, "busName"),
                    text(p, "tripTitle"), decimal(p, "amount"), text(p, "message"), event.eventId());
            case "TripDeclined" -> notifications.tripDeclined(uuid(p, "travellerId"), uuid(p, "tripId"), text(p, "busName"),
                    text(p, "tripTitle"), text(p, "message"), event.eventId());
            case "TripConfirmed" -> notifications.tripConfirmed(uuid(p, "ownerId"), uuid(p, "requestId"), text(p, "busName"),
                    text(p, "tripTitle"), text(p, "travellerName"), day(p, "startsOn"), day(p, "endsOn"), decimal(p, "amount"),
                    event.eventId());
            case "TripWithdrawn" -> notifications.tripWithdrawn(uuid(p, "ownerId"), text(p, "busName"), text(p, "tripTitle"),
                    text(p, "travellerName"), p.path("wasConfirmed").asBoolean(false), event.eventId());
            case "TripCompleted" -> notifications.tripCompleted(uuid(p, "travellerId"), uuid(p, "tripId"), text(p, "busName"),
                    event.eventId());
            case "TripReviewPosted" -> notifications.tripReviewed(uuid(p, "ownerId"), text(p, "busName"), text(p, "authorName"),
                    p.path("rating").asInt(), text(p, "comment"), event.eventId());
            default -> {
                // Nothing else from rentals or trips is news for anyone.
            }
        }
    }

    private static LocalDate day(JsonNode node, String field) {
        return LocalDate.parse(text(node, field));
    }
}
