package com.marketwave.commerce.domain.event;

import java.util.UUID;

/** How many places a pre-order has, how many are taken and whether the dealer takes more:
 * search-service shows it on result cards. Keyed by ad, so the latest count wins. */
public record PreorderCapacityChanged(UUID adId, int places, int registered, boolean open) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder-ad";
    }

    @Override
    public String aggregateId() {
        return adId.toString();
    }
}
