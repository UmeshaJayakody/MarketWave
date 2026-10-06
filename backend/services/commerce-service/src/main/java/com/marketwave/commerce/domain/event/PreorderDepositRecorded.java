package com.marketwave.commerce.domain.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The dealer recorded a deposit the buyer paid them directly: the buyer gets a note of it. */
public record PreorderDepositRecorded(UUID preorderId, UUID adId, String title, UUID sellerId, UUID buyerId,
                                      BigDecimal amount, String currency, LocalDate paidOn) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "preorder";
    }

    @Override
    public String aggregateId() {
        return preorderId.toString();
    }
}
