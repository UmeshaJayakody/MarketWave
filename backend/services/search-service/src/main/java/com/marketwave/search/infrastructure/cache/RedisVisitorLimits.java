package com.marketwave.search.infrastructure.cache;

import com.marketwave.search.application.port.VisitorLimits;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/** Hourly counters in Redis ({@code INCR}, expiring with the hour), shared by every replica. */
@Component
public class RedisVisitorLimits implements VisitorLimits {

    private static final Logger log = LoggerFactory.getLogger(RedisVisitorLimits.class);

    private final StringRedisTemplate redis;
    private final Clock clock;

    public RedisVisitorLimits(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    @Override
    public boolean allow(String action, String visitor, int perHour) {
        long hour = clock.instant().getEpochSecond() / 3600;
        String key = "search:v1:limit:" + action + ":" + visitor + ":" + hour;
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1) {
                redis.expire(key, Duration.ofHours(1));
            }
            return count == null || count <= perHour;
        } catch (RuntimeException e) {
            log.debug("Visitor limit unavailable, allowing: {}", e.toString());
            return true;
        }
    }
}
