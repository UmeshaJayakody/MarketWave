package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class BlogPostResponse {
    private UUID id;
    private UUID authorId;
    private String title;
    private String slug;
    private String excerpt;
    private String content;
    private String coverImageUrl;
    private String status;
    private Instant publishedAt;
    private Integer views;
    private List<BlogTagResponse> tags;
    private Instant createdAt;
    private Instant updatedAt;
}
