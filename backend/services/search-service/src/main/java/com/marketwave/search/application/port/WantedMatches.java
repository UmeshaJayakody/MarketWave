package com.marketwave.search.application.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Ads matched to wanted requests, and the live ads they refer to (from the read model). */
public interface WantedMatches {

    /** Open requests this newly live ad fits for the first time; each is recorded once. */
    List<Match> recordAutomatic(UUID adId, Instant now);

    /** One of the seller's live ads, if it is one. */
    Optional<Ad> liveAdOf(UUID adId, UUID sellerId);

    /** Records a seller's offer. Returns false if the ad was already matched to the request. */
    boolean recordOffer(UUID requestId, UUID adId, UUID sellerId, String message, Instant now);

    int offersBy(UUID requestId, UUID sellerId);

    /** What has been matched to a request, newest first, with whether each ad is still live. */
    List<MatchedAd> matchesOf(UUID requestId);

    record Match(UUID requestId, UUID buyerId, String title) {
    }

    record Ad(UUID id, String slug, String title, BigDecimal price, String currency, String city, String coverImageUrl) {
    }

    record MatchedAd(Ad ad, boolean live, boolean offered, String message, Instant matchedAt) {
    }
}
