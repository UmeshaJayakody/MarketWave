package com.marketwave.search.application.port;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Reverse search: instead of running every saved search against all ads, run one new ad
 * against all saved searches. Each match is recorded once, so the same ad never alerts the
 * same search twice.
 */
public interface SavedSearchMatcher {

    /** Saved searches (with alerts on) this live ad matches for the first time. */
    List<Match> recordMatches(UUID adId, Instant now);

    record Match(UUID savedSearchId, UUID userId, String name, String queryString) {
    }
}
