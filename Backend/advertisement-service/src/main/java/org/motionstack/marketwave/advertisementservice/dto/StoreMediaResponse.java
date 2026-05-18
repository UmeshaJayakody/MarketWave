package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class StoreMediaResponse {
    private UUID id;
    private UUID storeId;
    private String url;
    private String mediaType;
    private String mediaView;
    private Integer sortOrder;
}
