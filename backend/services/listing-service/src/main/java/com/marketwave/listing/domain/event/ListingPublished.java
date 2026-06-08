package com.marketwave.listing.domain.event;

import java.util.UUID;

/** The ad went live (approved, auto-approved, reactivated). */
public record ListingPublished(UUID adId, ListingSnapshot listing) implements ListingEvent {
}
