package com.marketwave.listing.domain.event;

import java.util.UUID;

/**
 * The ad went live. {@code cause} says why, so consumers can tell news from routine:
 * notification-service tells the seller when a moderator (or the automatic check) approved
 * it, but not when they resumed it themselves.
 */
public record ListingPublished(UUID adId, ListingSnapshot listing, String cause) implements ListingEvent {

    public static final String APPROVED = "APPROVED";
    public static final String AUTO_APPROVED = "AUTO_APPROVED";
    public static final String RESUMED = "RESUMED";
    public static final String REACTIVATED = "REACTIVATED";
}
