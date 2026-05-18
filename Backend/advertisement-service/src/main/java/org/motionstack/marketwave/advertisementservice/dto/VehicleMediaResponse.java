package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class VehicleMediaResponse {
    private UUID id;
    private UUID adId;
    private String url;
    private String mediaType;
    private String mediaView;
    private Integer sortOrder;
}
