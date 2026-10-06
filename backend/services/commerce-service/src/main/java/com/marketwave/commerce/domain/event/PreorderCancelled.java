package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** The buyer cancelled their registration: the dealer is told why, and a place is free again. */
public record PreorderCancelled(UUID preorderId, UUID adId, String title, UUID sellerId, UUID buyerId, String buyerName,
                                String reason) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
