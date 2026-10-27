package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** The ad has a slot (free or paid): listing-service sends it on to review or publishes it. */
public record SlotReserved(UUID adId, UUID userId, String source) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "listing";
    }

    @Override
    public String aggregateId() {
        return adId.toString();
    }
}
