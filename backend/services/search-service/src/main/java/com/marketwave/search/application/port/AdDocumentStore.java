package com.marketwave.search.application.port;

import com.marketwave.search.domain.AdDocument;

import java.time.Instant;
import java.util.List;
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

    /**
     * How many places a pre-order has, how many are taken and whether it takes registrations,
     * as commerce-service last reported. Returns false if a newer report was already applied.
     */
    boolean preorderCapacity(UUID adId, int places, int registered, boolean open, Instant eventAt);

    /** Deletes tombstones older than the cut-off; returns how many. */
    int purgeTombstones(Instant before);

    /** A live ad whose text has no vector from the current model yet. */
    record PendingEmbedding(UUID adId, String input) {
    }

    /** Live ads still to embed with this model, newest first. */
    List<PendingEmbedding> pendingEmbeddings(String model, int limit);

    /**
     * Stores the vector made from {@code input}, unless the ad's text changed meanwhile (the
     * job will embed the new text next time). Returns whether it was stored.
     */
    boolean storeEmbedding(UUID adId, String input, float[] vector, String model, Instant at);
}
