package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

@Data
public class StorePageConfigRequest {
    private String primaryColor;
    private String heroText;
    private String sections;
    private String layout;
    private String metaTitle;
    private String metaDescription;
}
