package com.marketwave.listing.domain.event;

import java.util.UUID;

/** A live ad changed (price, details, photos). */
public record ListingUpdated(UUID adId, ListingSnapshot listing) implements ListingEvent {
}
