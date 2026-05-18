package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
public class GarageItemResponse {
    private UUID id;
    private UUID userId;
    private Long brandId;
    private Long modelId;
    private Integer year;
    private Integer mileage;
    private String color;
    private String vin;
    private String notes;
    private BigDecimal estimatedPrice;
    private String currency;
    private Instant lastEstimatedAt;
    private Instant createdAt;
}
