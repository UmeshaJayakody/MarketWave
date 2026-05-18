package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class StoreMediaRequest {
    @NotNull
    private UUID storeId;

    @NotBlank
    private String url;

    @NotBlank
    private String mediaType;

    @NotBlank
    private String mediaView;

    private Integer sortOrder;
}
