package com.marketwave.identity.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * One refresh token in a session ("family"). Rotation revokes the presented token and
 * issues its successor in the same family; the family's start time caps how long a session
 * can live however often it is refreshed.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    @Column(name = "session_started_at", nullable = false)
    private Instant sessionStartedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "replaced_by_id")
    private UUID replacedById;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "ip_address")
    private String ipAddress;

    protected RefreshToken() {
    }

    private RefreshToken(UUID userId, UUID familyId, String tokenHash, Instant sessionStartedAt, Instant expiresAt,
                         String userAgent, String ipAddress) {
        super(UuidV7.generate());
        this.userId = userId;
        this.familyId = familyId;
        this.tokenHash = tokenHash;
        this.sessionStartedAt = sessionStartedAt;
        this.expiresAt = expiresAt;
        this.userAgent = truncate(userAgent, 300);
        this.ipAddress = truncate(ipAddress, 64);
    }

    /** First token of a new session. */
    public static RefreshToken startSession(UUID userId, String tokenHash, Instant now, Duration ttl,
                                            String userAgent, String ipAddress) {
        return new RefreshToken(userId, UuidV7.generate(), tokenHash, now, now.plus(ttl), userAgent, ipAddress);
    }

    /** Successor in the same session; never outlives the session's maximum age. */
    public RefreshToken successor(String newTokenHash, Instant now, Duration ttl, Duration sessionMaxAge,
                                  String userAgent, String ipAddress) {
        Instant sessionEnd = sessionStartedAt.plus(sessionMaxAge);
        Instant expiry = now.plus(ttl).isBefore(sessionEnd) ? now.plus(ttl) : sessionEnd;
        return new RefreshToken(userId, familyId, newTokenHash, sessionStartedAt, expiry, userAgent, ipAddress);
    }

    public void markRotated(UUID successorId, Instant now) {
        this.revokedAt = now;
        this.replacedById = successorId;
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    /** Rotated moments ago: a concurrent refresh from another tab, not a stolen token. */
    public boolean wasRotatedWithin(Duration grace, Instant now) {
        return replacedById != null && revokedAt != null && revokedAt.plus(grace).isAfter(now);
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getSessionStartedAt() {
        return sessionStartedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public UUID getReplacedById() {
        return replacedById;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
