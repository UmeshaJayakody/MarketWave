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

import java.util.UUID;

import static com.marketwave.notification.infrastructure.messaging.Payloads.decimal;
import static com.marketwave.notification.infrastructure.messaging.Payloads.text;
import static com.marketwave.notification.infrastructure.messaging.Payloads.uuid;

/**
 * Slots, payments, auctions and reservations: an ad waiting for a paid slot, receipts, outbid,
 * won, auctions ended, and reservations made, answered or written on.
 */
@Component
public class CommerceEventsConsumer extends IdempotentEventHandler {

    private final ActivityNotifications notifications;
    private final Freshness freshness;

    public CommerceEventsConsumer(EventHandlerSupport support, ActivityNotifications notifications, Freshness freshness) {
        super(support);
        this.notifications = notifications;
        this.freshness = freshness;
    }

    @KafkaListener(topics = Topics.COMMERCE_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "notification.commerce-events";
    }

    @Override
    protected void apply(EventEnvelope event) {
        if (!freshness.isNews(event)) {
            return;
        }
        JsonNode p = event.payload();
        switch (event.eventType()) {
            case "SlotRejected" -> notifications.slotNeeded(uuid(p, "userId"), uuid(p, "adId"), p.get("categoryId").asInt(),
                    decimal(p, "slotPrice"), text(p, "currency"), event.eventId());
            case "PaymentSucceeded" -> notifications.paymentSucceeded(uuid(p, "userId"), p.get("quantity").asInt(),
                    decimal(p, "amount"), text(p, "currency"), event.eventId());
            case "PaymentFailed" -> notifications.paymentFailed(uuid(p, "userId"), decimal(p, "amount"),
                    text(p, "currency"), text(p, "reason"), event.eventId());
            case "BidPlaced" -> {
                UUID previous = uuid(p, "previousLeaderId");
                if (previous != null && !previous.equals(uuid(p, "bidderId"))) {
                    notifications.outbid(previous, uuid(p, "auctionId"), text(p, "title"), text(p, "slug"),
                            decimal(p, "amount"), text(p, "currency"), event.eventId());
                }
            }
            case "AuctionEnded" -> {
                UUID winner = uuid(p, "winnerId");
                if (winner != null) {
                    notifications.auctionWon(winner, text(p, "title"), text(p, "slug"), decimal(p, "finalPrice"),
                            text(p, "currency"), event.eventId());
                }
                notifications.auctionEnded(uuid(p, "sellerId"), text(p, "title"), text(p, "slug"), text(p, "outcome"),
                        decimal(p, "finalPrice"), text(p, "currency"), p.get("bidCount").asInt(), event.eventId());
            }
            case "PreorderCreated" -> notifications.reservationNew(uuid(p, "sellerId"), uuid(p, "preorderId"),
                    text(p, "title"), text(p, "buyerName"), decimal(p, "offerAmount"), text(p, "currency"), event.eventId());
            case "PreorderStatusChanged" -> {
                UUID seller = uuid(p, "sellerId");
                boolean bySeller = seller.equals(uuid(p, "changedBy"));
                notifications.reservationUpdated(bySeller ? uuid(p, "buyerId") : seller, uuid(p, "preorderId"),
                        text(p, "title"), text(p, "status"), bySeller, event.eventId());
            }
            case "PreorderMessagePosted" -> notifications.reservationNote(uuid(p, "recipientId"), uuid(p, "preorderId"),
                    text(p, "title"), text(p, "preview"), event.eventId());
            default -> {
                // Slot reservations are not news for anyone.
            }
        }
    }
}
