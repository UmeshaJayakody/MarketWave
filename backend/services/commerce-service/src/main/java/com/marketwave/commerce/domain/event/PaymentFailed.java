package com.marketwave.commerce.domain.event;

import java.math.BigDecimal;
import java.util.UUID;

/** The gateway reported a failed or cancelled payment; nothing was credited. */
public record PaymentFailed(UUID paymentId, UUID userId, String status, String reason, BigDecimal amount,
                            String currency) implements CommerceEvent {

    @Override
    public String aggregateType() {
        return "user";
    }

    @Override
    public String aggregateId() {
        return userId.toString();
    }
}
