package com.marketwave.listing.domain.event;

import java.util.UUID;

/** Waiting for an ad slot: commerce-service reserves one (free quota or paid) and answers. */
public record ListingSubmitted(UUID adId, UUID ownerId, UUID storeId, int categoryId, String country, boolean renewal) implements ListingEvent {
}
