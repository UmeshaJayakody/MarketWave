package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** The dealer moved a registered buyer to another stage: the buyer is told, with the dealer's note. */
public record PreorderStageChanged(UUID preorderId, UUID adId, String title, String slug, UUID sellerId, UUID buyerId,
                                   String stage, String note, boolean completed) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
