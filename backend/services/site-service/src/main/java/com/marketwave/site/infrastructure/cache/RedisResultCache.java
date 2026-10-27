package com.marketwave.site.infrastructure.cache;

import com.marketwave.site.application.port.ResultCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Cache-aside in Redis, shared by every search-service replica, with two guards against
 * the thundering herd:
 * <ul>
 *   <li>TTLs get ±10% jitter, so keys written together (say, after a deploy) do not all
 *       expire in the same second and send every request to the database at once;</li>
 *   <li>concurrent misses for one key on this replica share a single computation (single
 *       flight) instead of each running the same query.</li>
 * </ul>
 * Redis being down only costs speed: reads and writes that fail fall through to the loader.
 */
@Component
public class RedisResultCache implements ResultCache {

    private static final Logger log = LoggerFactory.getLogger(RedisResultCache.class);
    private static final String PREFIX = "site:v1:";

    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final ConcurrentHashMap<String, CompletableFuture<Object>> inFlight = new ConcurrentHashMap<>();

    public RedisResultCache(StringRedisTemplate redis, JsonMapper json) {
        this.redis = redis;
        this.json = json;
    }

    @Override
    public <T> T get(String key, Class<T> type, Duration ttl, Supplier<T> loader) {
        String redisKey = PREFIX + key;
        T cached = read(redisKey, type);
        if (cached != null) {
            return cached;
        }

        CompletableFuture<Object> mine = new CompletableFuture<>();
        CompletableFuture<Object> running = inFlight.putIfAbsent(redisKey, mine);
        if (running != null) {
            try {
                return type.cast(running.join());
            } catch (CompletionException e) {
                throw e.getCause() instanceof RuntimeException cause ? cause : e;
            }
        }
        try {
            T value = loader.get();
            write(redisKey, value, jittered(ttl));
            mine.complete(value);
            return value;
        } catch (RuntimeException e) {
            mine.completeExceptionally(e);
            throw e;
        } finally {
            inFlight.remove(redisKey, mine);
        }
    }

    @Override
    public void evict(String key) {
        try {
            redis.delete(PREFIX + key);
        } catch (RuntimeException e) {
            log.warn("Cache eviction failed for {}: {}", key, e.toString());
        }
    }

    static Duration jittered(Duration ttl) {
        double factor = 0.9 + ThreadLocalRandom.current().nextDouble() * 0.2;
        return Duration.ofMillis(Math.max(1, Math.round(ttl.toMillis() * factor)));
    }

    private <T> T read(String key, Class<T> type) {
        try {
            String value = redis.opsForValue().get(key);
            return value == null ? null : json.readValue(value, type);
        } catch (RuntimeException e) {
            log.debug("Cache read failed for {}: {}", key, e.toString());
            return null;
        }
    }

    private void write(String key, Object value, Duration ttl) {
        try {
            redis.opsForValue().set(key, json.writeValueAsString(value), ttl);
        } catch (RuntimeException e) {
            log.debug("Cache write failed for {}: {}", key, e.toString());
        }
    }
}
