package com.marketwave.search.application.port;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Cache-aside for computed results that many visitors share (facet counts, suggestions,
 * home-page stats). An unavailable cache must never fail a request: it just computes.
 */
public interface ResultCache {

    /** The cached value, or the loader's; a loader returning null (nothing worth keeping) is not cached. */
    <T> T get(String key, Class<T> type, Duration ttl, Supplier<T> loader);
}
