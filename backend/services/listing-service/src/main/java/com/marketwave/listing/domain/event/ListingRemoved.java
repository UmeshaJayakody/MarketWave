package com.marketwave.listing.domain.event;

import java.util.UUID;

/**
 * Deleted by the owner, or taken down by a moderator ({@code byModerator}, with the reason the
 * seller is shown). Commerce releases a slot it reserved for an ad that never went live.
 */
public record ListingRemoved(UUID adId, UUID ownerId, String previousStatus, String reason, String title,
                             boolean byModerator) implements ListingEvent {
}
