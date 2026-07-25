package com.marketwave.commerce.domain.event;

import java.math.BigDecimal;
import java.util.UUID;

/** A buyer asked to reserve a vehicle: notification-service tells the seller. */
public record PreorderCreated(UUID preorderId, UUID adId, String title, String slug, UUID sellerId, UUID buyerId,
                              String buyerName, BigDecimal offerAmount, String currency) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
