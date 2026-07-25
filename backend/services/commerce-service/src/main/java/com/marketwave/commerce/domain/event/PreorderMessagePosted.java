package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** A note in a reservation's thread: the other side is told. */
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
