package com.marketwave.site.domain.event;

import java.util.UUID;

public record StoreCreated(UUID storeId, String handle, String name, UUID ownerId, String country, String city)
        implements SiteEvent {
}
