package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class PreorderResponse {
    private UUID id;
    private UUID adId;
    private UUID customerId;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String message;
    private BigDecimal budgetMin;
    private BigDecimal budgetMax;
    private String currency;
    private String note;
    private LocalDate availableFrom;
    private BigDecimal depositAmount;
    private String depositCurrency;
    private UUID paymentId;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}
