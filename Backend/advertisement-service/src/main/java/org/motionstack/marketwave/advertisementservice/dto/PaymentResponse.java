package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
public class PaymentResponse {
    private UUID id;
    private UUID userId;
    private String purpose;
    private UUID referenceId;
    private BigDecimal amount;
    private String currency;
    private String gateway;
    private String gatewayPaymentId;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}
