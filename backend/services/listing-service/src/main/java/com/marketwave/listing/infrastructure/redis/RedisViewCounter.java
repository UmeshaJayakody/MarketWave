package com.marketwave.listing.infrastructure.redis;

import com.marketwave.listing.application.port.ViewCounter;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * View counting in Redis.
 * <ul>
 *   <li>Dedupe: {@code SET view:seen:{ad}:{viewer} NX EX 30m}, so refreshing a page does not
 *       inflate the count.</li>
 *   <li>Count: {@code INCR view:pending:{ad}} and remember the ad in a set.</li>
 *   <li>Drain: {@code SPOP} ad IDs from the set, then {@code GETDEL} each counter. A view that
 *       lands in between re-adds the ad to the set, so nothing is lost or counted twice.</li>
 * </ul>
 */
public class RedisViewCounter implements ViewCounter {

    private static final String PENDING_ADS = "view:pending-ads";
    private static final Duration DEDUPE_WINDOW = Duration.ofMinutes(30);
    private static final int DRAIN_BATCH = 500;

    private final StringRedisTemplate redis;

    public RedisViewCounter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void record(UUID adId, String viewerKey) {
        Boolean firstView = redis.opsForValue().setIfAbsent("view:seen:" + adId + ":" + viewerKey, "1", DEDUPE_WINDOW);
        if (Boolean.TRUE.equals(firstView)) {
            redis.opsForValue().increment("view:pending:" + adId);
            redis.opsForSet().add(PENDING_ADS, adId.toString());
        }
    }

    @Override
    public Map<UUID, Long> drain() {
        Map<UUID, Long> counts = new HashMap<>();
        List<String> adIds = redis.opsForSet().pop(PENDING_ADS, DRAIN_BATCH);
        if (adIds == null) {
            return counts;
        }
        for (String adId : adIds) {
            String value = redis.opsForValue().getAndDelete("view:pending:" + adId);
            if (value != null) {
                counts.merge(UUID.fromString(adId), Long.parseLong(value), Long::sum);
            }
        }
        return counts;
    }
}
