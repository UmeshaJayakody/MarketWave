package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class VehicleAdResponse {
    private UUID id;
    private UUID ownerId;
    private UUID storeId;
    private String title;
    private String description;
    private Long brandId;
    private Long modelId;
    private Long bodyTypeId;
    private Long categoryId;
    private List<VehicleMediaResponse> media;
    private Integer year;
    private Integer mileage;
    private String fuelType;
    private String transmission;
    private String condition;
    private BigDecimal price;
    private String currency;
    private String country;
    private String city;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String address;
    private String status;
    private Boolean isBiddingEnabled;
    private Boolean isPreorderEnabled;
    private Integer viewCount;
    private Long likeCount;
    private Instant createdAt;
    private Instant updatedAt;
}
