package com.marketwave.assistant.infrastructure.limits;

import com.marketwave.assistant.application.port.AskLimits;
import com.marketwave.assistant.domain.Asker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Counters in Redis, one per asker per day (UTC) and one for the site's tokens per day, kept two
 * days. If Redis can't be reached the limits let questions through (and say so in the log):
 * the assistant stays up, at the cost of strictness for a while, as the gateway's limiter does.
 */
@Component
public class RedisAskLimits implements AskLimits {

    private static final Logger log = LoggerFactory.getLogger(RedisAskLimits.class);
    private static final Duration KEEP = Duration.ofDays(2);

    private final StringRedisTemplate redis;
    private final Clock clock;

    public RedisAskLimits(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    @Override
    public boolean tryAsk(Asker asker, int perDay) {
        String key = askedKey(asker);
        try {
            Long asked = redis.opsForValue().increment(key);
            if (asked != null && asked == 1) {
                redis.expire(key, KEEP);
            }
            if (asked != null && asked > perDay) {
                redis.opsForValue().decrement(key);
                return false;
            }
            return true;
        } catch (RuntimeException e) {
            log.warn("Question limits unavailable, letting the question through: {}", e.toString());
            return true;
        }
    }

    @Override
    public int askedToday(Asker asker) {
        return (int) read(askedKey(asker));
    }

    @Override
    public void spend(long tokens) {
        String key = "assistant:v1:tokens:" + today();
        try {
            Long total = redis.opsForValue().increment(key, tokens);
            if (total != null && total == tokens) {
                redis.expire(key, KEEP);
            }
        } catch (RuntimeException e) {
            log.warn("Couldn't count {} tokens: {}", tokens, e.toString());
        }
    }

    @Override
    public long spentToday() {
        return read("assistant:v1:tokens:" + today());
    }

    private long read(String key) {
        try {
            String value = redis.opsForValue().get(key);
            return value == null ? 0 : Long.parseLong(value);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private String askedKey(Asker asker) {
        return "assistant:v1:asked:" + asker.limitKey() + ":" + today();
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
