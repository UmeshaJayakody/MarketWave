package com.marketwave.identity.application;

import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.UnauthorizedException;
import com.marketwave.identity.application.port.DealerSites.DealerSite;
import com.marketwave.identity.domain.Emails;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Email + password sign-in with per-account lockout. */
@Service
public class AuthenticationService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final IdentityProperties properties;
    private final Clock clock;
    private final CustomerSites sites;
    /** Compared against when the email is unknown, so both paths take the same time. */
    private final String dummyHash;

    public AuthenticationService(UserRepository users, PasswordEncoder passwordEncoder, SessionService sessions,
                                 IdentityProperties properties, Clock clock, CustomerSites sites) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.properties = properties;
        this.clock = clock;
        this.sites = sites;
        this.dummyHash = passwordEncoder.encode("timing-equalizer-not-a-real-password");
    }

    /**
     * Failed attempts are written and then an exception is thrown. Exceptions normally roll
     * the transaction back, which would also undo the attempt counter, so they are excluded
     * with {@code noRollbackFor}. On a dealer's website only that site's customers can sign in;
     * on MarketWave only MarketWave accounts.
     */
    @Transactional(noRollbackFor = {UnauthorizedException.class, ForbiddenException.class})
    public AuthResult login(String email, String password, ClientInfo client, String site) {
        UUID siteId = sites.requireOpen(site).map(DealerSite::storeId).orElse(null);
        Instant now = clock.instant();
        String normalized = Emails.normalize(email);
        users.lockByEmail(siteId, normalized);
        Optional<User> found = users.findByEmail(siteId, normalized);
        if (found.isEmpty()) {
            passwordEncoder.matches(password, dummyHash);
            throw invalidCredentials();
        }

        User user = found.get();
        if (user.isLocked(now)) {
            long minutes = Math.max(1, Duration.between(now, user.getLockedUntil()).toMinutes());
            throw new UnauthorizedException("ACCOUNT_LOCKED",
                    "Too many failed attempts. Try again in " + minutes + " minute(s) or reset your password.",
                    Map.of("retryAfterMinutes", minutes));
        }
        if (!user.hasPassword() || !passwordEncoder.matches(password, user.getPasswordHash())) {
            if (!user.hasPassword()) {
                passwordEncoder.matches(password, dummyHash);
            }
            user.recordFailedLogin(now, properties.maxFailedLogins(), properties.lockDuration());
            throw invalidCredentials();
        }
        if (!user.isActive()) {
            throw new ForbiddenException("ACCOUNT_SUSPENDED", "This account has been suspended. Contact support.");
        }

        user.recordSuccessfulLogin(now);
        if (passwordEncoder.upgradeEncoding(user.getPasswordHash())) {
            user.changePasswordHash(passwordEncoder.encode(password));
        }
        return sessions.startSession(user, client);
    }

    private static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException("INVALID_CREDENTIALS", "Email or password is incorrect");
    }
}
