package com.marketwave.search.domain.event;

import com.marketwave.commons.events.DomainEvent;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * An ad fits a buyer's wanted request: found when it was published, or offered by its seller
 * (with a message). notification-service tells the buyer, with what the notice shows.
 */
public record WantedMatched(
        UUID requestId,
        UUID buyerId,
        String requestTitle,
        UUID adId,
        String adSlug,
        String adTitle,
        BigDecimal price,
        String currency,
        String city,
        String coverImageUrl,
        boolean offered,
        String message) implements DomainEvent {

    @Override
    public String aggregateType() {
        return "wanted-request";
    }

    @Override
    public String aggregateId() {
        return requestId.toString();
    }
}
