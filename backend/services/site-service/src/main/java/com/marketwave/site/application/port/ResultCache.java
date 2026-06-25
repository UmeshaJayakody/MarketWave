package com.marketwave.site.application.port;

import java.time.Duration;
import java.util.function.Supplier;

/** Cache-aside for data every visitor shares (published sites). Unavailable cache = compute. */
public interface ResultCache {

    <T> T get(String key, Class<T> type, Duration ttl, Supplier<T> loader);

    void evict(String key);
}
