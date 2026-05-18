package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class GarageItemRequest {
    private Long brandId;
    private Long modelId;
    private Integer year;
    private Integer mileage;
    private String color;
    private String vin;
    private String notes;
    private BigDecimal estimatedPrice;
    private String currency;
}
