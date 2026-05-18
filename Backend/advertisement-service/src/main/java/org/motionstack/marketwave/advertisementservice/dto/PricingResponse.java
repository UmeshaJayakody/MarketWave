package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class PricingResponse {
    private Long id;
    private String country;
    private Long categoryId;
    private LocalDate month;
    private BigDecimal basePrice;
    private BigDecimal extraAdPrice;
    private BigDecimal storeSubscriptionPrice;
    private String currency;
}
