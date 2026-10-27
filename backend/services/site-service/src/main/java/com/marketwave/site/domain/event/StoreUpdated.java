package com.marketwave.site.domain.event;

import java.util.UUID;

/** The public profile changed (name, logo, city...). */
public record StoreUpdated(UUID storeId, String handle, String name, String logoUrl, String city) implements SiteEvent {
}
