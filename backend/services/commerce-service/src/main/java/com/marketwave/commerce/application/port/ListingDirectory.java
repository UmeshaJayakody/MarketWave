package com.marketwave.commerce.application.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * commerce-service's copy of listings, kept from listing events (event-carried state), so
 * auctions and preorders can check who owns an ad and whether it is live without calling
 * listing-service. Changes apply in event-time order: a late or replayed event never
 * overwrites a newer state.
 */
public interface ListingDirectory {

    record Listing(UUID adId, UUID ownerId, UUID storeId, String title, String slug, BigDecimal price, String currency,
                   String imageUrl, boolean live) {
    }

    Optional<Listing> find(UUID adId);

    void live(Listing listing, Instant eventAt);

    void notLive(UUID adId, Instant eventAt);
}
