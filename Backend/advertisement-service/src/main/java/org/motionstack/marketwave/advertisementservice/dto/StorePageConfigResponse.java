package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class StorePageConfigResponse {
    private UUID storeId;
    private String primaryColor;
    private String heroText;
    private String sections;
    private String layout;
    private String metaTitle;
    private String metaDescription;
}
