package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** The seller (or, cancelling, the buyer) moved a reservation on: the other side is told. */
public record PreorderStatusChanged(UUID preorderId, UUID adId, String title, String slug, UUID sellerId, UUID buyerId,
                                    String status, UUID changedBy) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
