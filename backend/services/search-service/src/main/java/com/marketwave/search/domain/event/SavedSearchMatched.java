package com.marketwave.search.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A newly published ad matches a saved search with alerts on. Published on
 * {@code marketwave.search.events}; notification-service turns it into an in-app or email
 * alert (and batches bursts into digests). Carries what the alert shows, so the notifier
 * never calls back into search or listing.
 */
public record SavedSearchMatched(
        UUID savedSearchId,
        UUID userId,
        String searchName,
        String searchQuery,
        UUID adId,
        String adSlug,
        String adTitle,
        BigDecimal price,
        String currency,
        String city,
        String coverImageUrl) implements DomainEvent {

    @Override
    public String aggregateType() {
        return "saved-search";
    }

    @Override
    public String aggregateId() {
        return savedSearchId.toString();
    }
}
