package com.marketwave.commerce.domain.event;

import java.math.BigDecimal;
import java.util.UUID;

/** Money received and the slots credited, in the same transaction. */
public record PaymentSucceeded(UUID paymentId, UUID userId, int categoryId, String product, int quantity,
                               BigDecimal amount, String currency) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "user";
    }

    @Override
    public String aggregateId() {
        return userId.toString();
    }
}
