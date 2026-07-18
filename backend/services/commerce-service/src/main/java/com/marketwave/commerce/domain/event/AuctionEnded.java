package com.marketwave.commerce.domain.event;

import java.math.BigDecimal;
import java.util.UUID;

/** Time ran out: sold to the highest bidder, or the reserve was not met, or nobody bid. */
public record AuctionEnded(UUID auctionId, UUID adId, String title, String slug, UUID sellerId, UUID winnerId,
                           BigDecimal finalPrice, String currency, String outcome, int bidCount) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "auction";
    }

    @Override
    public String aggregateId() {
        return auctionId.toString();
    }
}
