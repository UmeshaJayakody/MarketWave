package com.marketwave.listing.domain.event;

import java.util.UUID;

/** The ad left the live listings but still exists: sold, paused, expired, or back in review. */
public record ListingUnpublished(UUID adId, String status, String reason, UUID ownerId, String title)
        implements ListingEvent {
}
