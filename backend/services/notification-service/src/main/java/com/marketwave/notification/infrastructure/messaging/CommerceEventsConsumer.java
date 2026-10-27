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
 * won, auctions ended, and pre-orders: registrations, stages, deposits, cancellations and messages.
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
            case "PreorderRegistered" -> notifications.preorderRegistered(uuid(p, "sellerId"), uuid(p, "preorderId"),
                    text(p, "title"), text(p, "buyerName"), p.get("registered").asInt(), p.get("places").asInt(),
                    event.eventId());
            case "PreorderStageChanged" -> notifications.preorderStage(uuid(p, "buyerId"), uuid(p, "preorderId"),
                    text(p, "title"), text(p, "stage"), text(p, "note"), p.get("completed").asBoolean(), event.eventId());
            case "PreorderDepositRecorded" -> notifications.preorderDeposit(uuid(p, "buyerId"), uuid(p, "preorderId"),
                    text(p, "title"), decimal(p, "amount"), text(p, "currency"), text(p, "paidOn"), event.eventId());
            case "PreorderCancelled" -> notifications.preorderClosed(uuid(p, "sellerId"), uuid(p, "preorderId"),
                    text(p, "title"), text(p, "buyerName"), text(p, "reason"), true, event.eventId());
            case "PreorderRemoved" -> notifications.preorderClosed(uuid(p, "buyerId"), uuid(p, "preorderId"),
                    text(p, "title"), null, text(p, "reason"), false, event.eventId());
            case "PreorderMessagePosted" -> notifications.preorderNote(uuid(p, "recipientId"), uuid(p, "preorderId"),
                    text(p, "title"), text(p, "preview"), event.eventId());
            default -> {
                // Slot reservations and pre-order places are not news for anyone.
            }
        }
    }
}
