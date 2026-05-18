package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class PaymentCreateRequest {
    @NotBlank
    private String purpose;
    private UUID referenceId;
    @NotNull
    private BigDecimal amount;
    @NotBlank
    private String currency;
}
