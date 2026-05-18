package org.motionstack.marketwave.advertisementservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class BlogPostRequest {
    @NotBlank
    private String title;
    private String slug;
    private String excerpt;
    @NotBlank
    private String content;
    private String coverImageUrl;
    private String status;
    private List<Long> tagIds;
}
