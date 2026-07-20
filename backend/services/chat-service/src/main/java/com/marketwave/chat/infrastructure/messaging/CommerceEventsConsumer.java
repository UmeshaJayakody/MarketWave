package com.marketwave.chat.infrastructure.messaging;

import com.marketwave.chat.application.AuctionRelay;
import com.marketwave.commons.events.EventEnvelope;
import com.marketwave.commons.events.EventsAutoConfiguration;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.consumer.EventHandlerSupport;
import com.marketwave.commons.events.consumer.IdempotentEventHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Auction events, pushed live to everyone watching. */
@Component
public class CommerceEventsConsumer extends IdempotentEventHandler {

    private final AuctionRelay auctions;

    public CommerceEventsConsumer(EventHandlerSupport support, AuctionRelay auctions) {
        super(support);
        this.auctions = auctions;
    }

    @KafkaListener(topics = Topics.COMMERCE_EVENTS, containerFactory = EventsAutoConfiguration.LISTENER_CONTAINER_FACTORY)
    void onMessage(String message) {
        handle(message);
    }

    @Override
    protected String consumerName() {
        return "chat.auction-relay";
    }

    @Override
    protected void apply(EventEnvelope event) {
        JsonNode p = event.payload();
        switch (event.eventType()) {
            case "BidPlaced" -> auctions.bid(UUID.fromString(p.get("auctionId").asString()), decimal(p, "amount"),
                    text(p, "currency"), p.get("bidCount").asInt(), text(p, "bidderName"), Instant.parse(text(p, "endsAt")));
            case "AuctionEnded" -> auctions.ended(UUID.fromString(p.get("auctionId").asString()), text(p, "outcome"),
                    decimal(p, "finalPrice"));
            default -> {
                // Slots and payments are not shown live.
            }
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.decimalValue();
    }
}
