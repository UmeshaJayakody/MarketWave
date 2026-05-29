package com.marketwave.identity.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.identity.domain.OneTimeToken;
import com.marketwave.identity.domain.OneTimeTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Issues and redeems single-use link tokens. Always part of a caller's transaction. */
@Service
public class OneTimeTokenService {

    private final OneTimeTokenRepository tokens;
    private final Clock clock;

    public OneTimeTokenService(OneTimeTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    /** Returns the raw token for the email link; older unused links of the same kind stop working. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String issue(UUID userId, OneTimeToken.Purpose purpose, Duration ttl) {
        Instant now = clock.instant();
        tokens.invalidateUnused(userId, purpose, now);
        String raw = SecureTokens.generate();
        tokens.save(new OneTimeToken(userId, purpose, SecureTokens.hash(raw), now, ttl));
        return raw;
    }

    /** Marks the token used and returns its user, or fails if it is unknown, used or expired. */
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID redeem(String rawToken, OneTimeToken.Purpose purpose) {
        Instant now = clock.instant();
        OneTimeToken token = Optional.ofNullable(rawToken)
                .filter(raw -> !raw.isBlank())
                .flatMap(raw -> tokens.findByTokenHashAndPurpose(SecureTokens.hash(raw), purpose))
                .filter(candidate -> candidate.isUsable(now))
                .orElseThrow(() -> new BadRequestException("INVALID_OR_EXPIRED_LINK",
                        "This link is invalid or has expired. Request a new one."));
        token.markUsed(now);
        return token.getUserId();
    }

    @Transactional(readOnly = true)
    public Optional<Instant> lastIssuedAt(UUID userId, OneTimeToken.Purpose purpose) {
        return tokens.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(userId, purpose).map(OneTimeToken::getCreatedAt);
    }
}
