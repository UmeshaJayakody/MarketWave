package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** A buyer registered for a pre-order vehicle: the dealer is told, and when the last place goes. */
public record PreorderRegistered(UUID preorderId, UUID adId, String title, String slug, UUID sellerId, UUID buyerId,
                                 String buyerName, int registered, int places) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
