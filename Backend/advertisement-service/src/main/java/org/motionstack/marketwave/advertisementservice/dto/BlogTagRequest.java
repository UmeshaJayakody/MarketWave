package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BlogTagRequest {
    @NotBlank
    private String name;
    private String slug;
}
