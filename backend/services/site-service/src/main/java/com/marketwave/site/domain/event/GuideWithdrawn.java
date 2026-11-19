package com.marketwave.site.domain.event;

import java.util.UUID;

/** A guide was taken down or deleted: no longer something to quote. */
public record GuideWithdrawn(UUID guideId, String slug) implements GuideEvent {
}
