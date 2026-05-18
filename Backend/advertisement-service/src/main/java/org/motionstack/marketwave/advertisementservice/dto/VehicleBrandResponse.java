package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

@Data
public class VehicleBrandResponse {
    private Long id;
    private String name;
    private String logoUrl;
    private String countryOfOrigin;
}
