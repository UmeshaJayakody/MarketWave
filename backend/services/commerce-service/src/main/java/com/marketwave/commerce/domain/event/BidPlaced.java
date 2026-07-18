package com.marketwave.commerce.domain.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A bid was accepted. The WebSocket hub pushes it to everyone watching the auction;
 * notification-service tells the previous leader they were outbid. {@code endsAt} may have
 * moved later (anti-sniping).
 */
public record BidPlaced(UUID auctionId, UUID adId, String title, String slug, UUID bidId, UUID bidderId,
                        String bidderName, BigDecimal amount, String currency, int bidCount, Instant endsAt,
                        UUID previousLeaderId, UUID sellerId) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "auction";
    }

    @Override
    public String aggregateId() {
        return auctionId.toString();
    }
}
