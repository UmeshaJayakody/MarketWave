package com.marketwave.search.application.port;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Cache-aside for computed results that many visitors share (facet counts, suggestions,
 * home-page stats). An unavailable cache must never fail a request: it just computes.
 */
public interface ResultCache {

    <T> T get(String key, Class<T> type, Duration ttl, Supplier<T> loader);
}
