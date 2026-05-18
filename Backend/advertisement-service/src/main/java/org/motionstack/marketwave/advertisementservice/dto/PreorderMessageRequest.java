package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PreorderMessageRequest {
    @NotBlank
    private String message;
}
