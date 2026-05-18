package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
public class StoreResponse {
    private UUID id;
    private UUID ownerId;
    private String name;
    private String slug;
    private String description;
    private String phone;
    private String website;
    private String country;
    private String city;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String address;
    private String status;
    private List<StoreMediaResponse> media;
}
