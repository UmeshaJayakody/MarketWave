package com.marketwave.identity.application;

import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.error.UnauthorizedException;
import com.marketwave.identity.application.port.AccessTokenIssuer;
import com.marketwave.identity.domain.RefreshToken;
import com.marketwave.identity.domain.RefreshTokenRepository;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Sessions as refresh-token families.
 * <ul>
 *   <li><b>Rotation</b>: every refresh revokes the presented token and returns a new one.</li>
 *   <li><b>Reuse detection</b>: presenting an already-rotated token means someone else has a
 *       copy (the legitimate client already moved on), so the whole family is revoked and
 *       both parties must sign in again.</li>
 *   <li><b>Grace window</b>: two tabs refreshing at the same moment both present the same
 *       token; a rotation seconds ago is treated as that race, not as theft.</li>
 * </ul>
 * Revocations happen right before an exception, so those exceptions must not roll back the
 * transaction ({@code noRollbackFor}); otherwise the revoke would be undone.
 */
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final AccessTokenIssuer accessTokens;
    private final IdentityProperties properties;
    private final Clock clock;

    public SessionService(RefreshTokenRepository refreshTokens, UserRepository users, AccessTokenIssuer accessTokens,
                          IdentityProperties properties, Clock clock) {
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.accessTokens = accessTokens;
        this.properties = properties;
        this.clock = clock;
    }

    public record SessionView(UUID id, String userAgent, String ipAddress, Instant startedAt, Instant lastActiveAt,
                              Instant expiresAt, boolean current) {
    }

    /** Starts a new session (login, registration, Google sign-in). */
    @Transactional
    public AuthResult startSession(User user, ClientInfo client) {
        Instant now = clock.instant();
        String rawToken = SecureTokens.generate();
        RefreshToken token = RefreshToken.startSession(user.getId(), SecureTokens.hash(rawToken), now,
                properties.refreshTokenTtl(), client.userAgent(), client.ipAddress());
        refreshTokens.save(token);
        return new AuthResult(accessTokens.issue(user), rawToken, token.getExpiresAt(), UserView.of(user));
    }

    /**
     * @param site the dealer website the request comes from, or null on MarketWave: a session only
     *             works on the address it was started on
     */
    @Transactional(noRollbackFor = {UnauthorizedException.class, ForbiddenException.class})
    public AuthResult refresh(String rawToken, ClientInfo client, String site) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("REFRESH_TOKEN_MISSING", "Sign in to continue");
        }
        Instant now = clock.instant();
        RefreshToken presented = refreshTokens.findByTokenHashForUpdate(SecureTokens.hash(rawToken))
                .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN",
                        "Your session is no longer valid. Please sign in again."));

        if (presented.isRevoked() && !presented.wasRotatedWithin(properties.refreshReuseGrace(), now)) {
            int revoked = refreshTokens.revokeFamily(presented.getFamilyId(), now);
            log.warn("Refresh token reuse detected for user {} (session {}); revoked {} token(s)",
                    presented.getUserId(), presented.getFamilyId(), revoked);
            throw new UnauthorizedException("REFRESH_TOKEN_REUSED",
                    "For your security this session was ended. Please sign in again.");
        }
        if (presented.isExpired(now)) {
            throw new UnauthorizedException("SESSION_EXPIRED", "Your session expired. Please sign in again.");
        }

        User user = users.findById(presented.getUserId())
                .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Please sign in again."));
        if (!Objects.equals(user.getSiteHandle(), CustomerSites.normalize(site))) {
            throw new UnauthorizedException("INVALID_REFRESH_TOKEN", "Please sign in again.");
        }
        if (!user.isActive()) {
            refreshTokens.revokeFamily(presented.getFamilyId(), now);
            throw new ForbiddenException("ACCOUNT_SUSPENDED", "This account has been suspended");
        }

        String nextRawToken = SecureTokens.generate();
        RefreshToken next = presented.successor(SecureTokens.hash(nextRawToken), now, properties.refreshTokenTtl(),
                properties.sessionMaxAge(), client.userAgent(), client.ipAddress());
        refreshTokens.save(next);
        if (!presented.isRevoked()) {
            presented.markRotated(next.getId(), now);
        }
        return new AuthResult(accessTokens.issue(user), nextRawToken, next.getExpiresAt(), UserView.of(user));
    }

    /** Sign out: ends the session the token belongs to. Unknown tokens are ignored. */
    @Transactional
    public void endSession(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHash(SecureTokens.hash(rawToken))
                .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    /** "Sign out of this device" from the sessions list. */
    @Transactional
    public void endSession(UUID userId, UUID sessionId) {
        boolean owned = refreshTokens.findActiveSessions(userId, clock.instant()).stream()
                .anyMatch(token -> token.getFamilyId().equals(sessionId));
        if (!owned) {
            throw new NotFoundException("Session", sessionId);
        }
        refreshTokens.revokeFamily(sessionId, clock.instant());
    }

    /** After a password reset or suspension: every device must sign in again. */
    @Transactional
    public void endAllSessions(UUID userId) {
        refreshTokens.revokeAllForUser(userId, clock.instant());
    }

    /** After a password change: keep the device that made the change, end the others. */
    @Transactional
    public void endOtherSessions(UUID userId, String currentRawToken) {
        Optional<UUID> currentFamily = familyOf(currentRawToken);
        if (currentFamily.isPresent()) {
            refreshTokens.revokeAllForUserExceptFamily(userId, currentFamily.get(), clock.instant());
        } else {
            refreshTokens.revokeAllForUser(userId, clock.instant());
        }
    }

    @Transactional(readOnly = true)
    public List<SessionView> activeSessions(UUID userId, String currentRawToken) {
        UUID currentFamily = familyOf(currentRawToken).orElse(null);
        // During a refresh race a family can briefly have two live tokens; show it once.
        Map<UUID, RefreshToken> latestPerSession = new LinkedHashMap<>();
        for (RefreshToken token : refreshTokens.findActiveSessions(userId, clock.instant())) {
            latestPerSession.putIfAbsent(token.getFamilyId(), token);
        }
        return latestPerSession.values().stream()
                .map(token -> new SessionView(token.getFamilyId(), token.getUserAgent(), token.getIpAddress(),
                        token.getSessionStartedAt(), token.getCreatedAt(), token.getExpiresAt(),
                        token.getFamilyId().equals(currentFamily)))
                .toList();
    }

    private Optional<UUID> familyOf(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        return refreshTokens.findByTokenHash(SecureTokens.hash(rawToken)).map(RefreshToken::getFamilyId);
    }
}
