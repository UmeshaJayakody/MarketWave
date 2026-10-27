package com.marketwave.chat.infrastructure.realtime;

import com.marketwave.chat.application.port.Presence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.AbstractSubProtocolEvent;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who is connected, across all hub instances. Each user has a Redis hash
 * {@code presence:{userId}} with one field per instance that holds a connection of theirs; the
 * value is when that claim expires. Instances renew their claims every 20 seconds and drop
 * them when the user's last connection there closes. If an instance dies, its claims simply
 * expire within a minute, so nobody stays "online" forever after a crash.
 */
@Component
public class RedisPresence implements Presence {

    private static final Logger log = LoggerFactory.getLogger(RedisPresence.class);
    private static final Duration TTL = Duration.ofSeconds(60);
    private static final String PREFIX = "presence:";

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final String instanceId = UUID.randomUUID().toString();
    /** This instance's connections, by user. */
    private final Map<UUID, Set<String>> sessions = new ConcurrentHashMap<>();

    public RedisPresence(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    @Override
    public boolean isConnected(UUID userId) {
        if (sessions.containsKey(userId)) {
            return true;
        }
        try {
            long now = clock.millis();
            return redis.<String, String>opsForHash().entries(PREFIX + userId).values().stream()
                    .anyMatch(expiry -> Long.parseLong(expiry) > now);
        } catch (RuntimeException e) {
            log.debug("Presence lookup failed: {}", e.getMessage());
            return false;
        }
    }

    @EventListener
    void connected(SessionConnectedEvent event) {
        session(event).ifPresent(session -> {
            sessions.computeIfAbsent(session.userId(), user -> ConcurrentHashMap.newKeySet()).add(session.id());
            claim(session.userId());
        });
    }

    /** May fire more than once per session; removing a session twice is harmless. */
    @EventListener
    void disconnected(SessionDisconnectEvent event) {
        session(event).ifPresent(session -> {
            Set<String> remaining = sessions.computeIfPresent(session.userId(), (user, ids) -> {
                ids.remove(session.id());
                return ids.isEmpty() ? null : ids;
            });
            if (remaining == null) {
                release(session.userId());
            }
        });
    }

    @Scheduled(fixedDelay = 20_000, initialDelay = 20_000)
    void renewClaims() {
        sessions.keySet().forEach(this::claim);
    }

    private void claim(UUID userId) {
        try {
            String key = PREFIX + userId;
            redis.opsForHash().put(key, instanceId, String.valueOf(clock.millis() + TTL.toMillis()));
            redis.expire(key, TTL.multipliedBy(2));
        } catch (RuntimeException e) {
            log.debug("Presence update failed: {}", e.getMessage());
        }
    }

    private void release(UUID userId) {
        try {
            redis.opsForHash().delete(PREFIX + userId, instanceId);
        } catch (RuntimeException e) {
            log.debug("Presence update failed: {}", e.getMessage());
        }
    }

    private record Session(String id, UUID userId) {
    }

    private static Optional<Session> session(AbstractSubProtocolEvent event) {
        Principal user = event.getUser();
        String sessionId = SimpMessageHeaderAccessor.getSessionId(event.getMessage().getHeaders());
        if (user == null || sessionId == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Session(sessionId, UUID.fromString(user.getName())));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
