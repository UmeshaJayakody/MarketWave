package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** A note in a registration's thread (or the dealer's message to everyone registered): the other side is told. */
public record PreorderMessagePosted(UUID preorderId, UUID adId, String title, UUID senderId, UUID recipientId,
                                    String preview) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
