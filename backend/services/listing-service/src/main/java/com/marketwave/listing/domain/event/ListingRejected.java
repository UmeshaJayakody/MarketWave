package com.marketwave.listing.domain.event;

import java.util.UUID;

/** A moderator turned the ad down; the seller can fix it and submit again. */
public record ListingRejected(UUID adId, UUID ownerId, String title, String reason) implements ListingEvent {
}
