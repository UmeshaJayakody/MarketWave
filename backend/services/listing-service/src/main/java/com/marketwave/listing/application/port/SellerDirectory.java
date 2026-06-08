package com.marketwave.listing.application.port;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Public seller details shown on an ad, owned by identity-service. */
public interface SellerDirectory {

    record SellerSummary(UUID id, String displayName, String avatarUrl, String city, Instant memberSince,
                         boolean emailVerified) {
    }

    /** Empty when unknown or when identity-service is unavailable (the ad page still renders). */
    Optional<SellerSummary> find(UUID sellerId);
}
