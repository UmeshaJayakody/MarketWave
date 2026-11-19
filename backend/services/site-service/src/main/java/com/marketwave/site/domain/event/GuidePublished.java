package com.marketwave.site.domain.event;

import java.time.Instant;
import java.util.UUID;

/** A guide went live, or a live one was edited: its text as it now reads. */
public record GuidePublished(UUID guideId, String slug, String title, String excerpt, String body, String category,
                             String brandSlug, String modelSlug, Instant updatedAt) implements GuideEvent {
}
