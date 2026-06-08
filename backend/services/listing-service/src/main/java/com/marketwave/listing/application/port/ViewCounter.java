package com.marketwave.listing.application.port;

import java.util.Map;
import java.util.UUID;

/**
 * Counts ad views in Redis instead of updating a database row per page view; a scheduled
 * job moves the totals into Postgres in one batch.
 */
public interface ViewCounter {

    /** Counts a view unless this viewer was already counted for this ad recently. */
    void record(UUID adId, String viewerKey);

    /** Atomically takes the pending counts (they are reset to zero). */
    Map<UUID, Long> drain();
}
