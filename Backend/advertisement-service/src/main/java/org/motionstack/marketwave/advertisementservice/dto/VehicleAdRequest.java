package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class VehicleAdRequest {

    private UUID storeId;

    @NotBlank(message = "Title is required")
    @Size(max = 500)
    private String title;

    private String description;

    private Long brandId;
    private Long modelId;
    private Long bodyTypeId;
    private Long categoryId;

    @NotNull(message = "Year is required")
    @Min(1900) @Max(2100)
    private Integer year;

    @Min(0)
    private Integer mileage;

    private String fuelType;

    private String transmission;

    private String condition;

    @NotNull(message = "Price is required")
    @DecimalMin("0.01")
    private BigDecimal price;

    @NotBlank(message = "Currency is required")
    @Size(min = 3, max = 3)
    private String currency;

    @NotBlank(message = "Country is required")
    private String country;

    private String city;

    private BigDecimal latitude;
    private BigDecimal longitude;
    private String address;
    private String status;
    private Boolean isBiddingEnabled;
    private Boolean isPreorderEnabled;
}
