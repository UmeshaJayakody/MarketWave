package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class PreorderRequest {
    @NotNull
    private UUID adId;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String message;
    private BigDecimal budgetMin;
    private BigDecimal budgetMax;
    private String currency;
    private String note;
    private LocalDate availableFrom;
}
