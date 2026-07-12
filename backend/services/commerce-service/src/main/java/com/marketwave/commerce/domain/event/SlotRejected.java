package com.marketwave.commerce.domain.event;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * No free slot and no credit left: the ad waits for payment. Carries the price so the seller
 * can be told what publishing it costs. Buying credits later reserves a slot for it.
 */
public record SlotRejected(UUID adId, UUID userId, int categoryId, BigDecimal slotPrice, String currency)
        implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "listing";
    }

    @Override
    public String aggregateId() {
        return adId.toString();
    }
}
