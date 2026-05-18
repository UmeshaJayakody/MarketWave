package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;


@Data
public class VehicleModelRequest {
    @NotNull(message = "Brand ID is required")
    private Long brandId;

    @NotBlank(message = "Model name is required")
    private String name;
}
