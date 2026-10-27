package com.marketwave.chat.application;

import com.marketwave.chat.application.realtime.Delivery;
import com.marketwave.chat.application.realtime.RealtimeEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * commerce-service decides bids; this hub shows them. One hub instance consumes each auction
 * event and broadcasts it to the auction's public topic on every instance.
 */
@Component
public class AuctionRelay {

    public static String topic(UUID auctionId) {
        return "/topic/auctions/" + auctionId;
    }

    private final ApplicationEventPublisher localEvents;

    public AuctionRelay(ApplicationEventPublisher localEvents) {
        this.localEvents = localEvents;
    }

    public void bid(UUID auctionId, BigDecimal amount, String currency, int bidCount, String leader, Instant endsAt) {
        localEvents.publishEvent(new Delivery.Broadcast(topic(auctionId),
                new RealtimeEvent.AuctionBid(auctionId, amount, currency, bidCount, leader, endsAt)));
    }

    public void ended(UUID auctionId, String outcome, BigDecimal finalPrice) {
        localEvents.publishEvent(new Delivery.Broadcast(topic(auctionId),
                new RealtimeEvent.AuctionClosed(auctionId, outcome, finalPrice)));
    }
}
