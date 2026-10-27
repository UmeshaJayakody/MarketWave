package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** The dealer removed a registration: the buyer is told why. */
public record PreorderRemoved(UUID preorderId, UUID adId, String title, UUID sellerId, UUID buyerId, String reason) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
