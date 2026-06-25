package com.marketwave.site.domain.event;

import java.util.UUID;

public record SitePublished(UUID storeId, String handle, int versionNumber, UUID publishedBy) implements SiteEvent {
}
