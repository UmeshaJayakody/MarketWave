package com.marketwave.search.application.port;

import com.marketwave.search.domain.AdDocument;

import java.time.Instant;
import java.util.UUID;

/**
 * Writes to the read model. Every write carries the time of the event that caused it and
 * only applies if that is newer than what the row already reflects, so redelivered or
 * replayed events (Kafka is at-least-once) can never move a row backwards.
 */
public interface AdDocumentStore {

    /** Makes the ad live with this content. Returns false if a newer event was already applied. */
    boolean upsert(AdDocument document, Instant eventAt);

    /** Takes the ad out of results, keeping a tombstone. Returns false if a newer event was already applied. */
    boolean tombstone(UUID adId, Instant eventAt);

    /** Deletes tombstones older than the cut-off; returns how many. */
    int purgeTombstones(Instant before);
}
