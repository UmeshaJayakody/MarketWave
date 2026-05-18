package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StoreRequest {

    @NotBlank(message = "Store name is required")
    private String name;

    private String slug;

    @Size(max = 2000)
    private String description;

    private String phone;
    private String website;
    private String country;
    private String city;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String address;
    private String status;
}
