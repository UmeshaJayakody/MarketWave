package com.marketwave.identity.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.identity.application.mail.IdentityMail;
import com.marketwave.identity.application.port.DealerSites.DealerSite;
import com.marketwave.identity.domain.Emails;
import com.marketwave.identity.domain.OneTimeToken;
import com.marketwave.identity.domain.PasswordPolicy;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Service
public class PasswordService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final OneTimeTokenService oneTimeTokens;
    private final SessionService sessions;
    private final ApplicationEventPublisher mail;
    private final IdentityProperties properties;
    private final Clock clock;
    private final CustomerSites sites;

    public PasswordService(UserRepository users, PasswordEncoder passwordEncoder, OneTimeTokenService oneTimeTokens,
                           SessionService sessions, ApplicationEventPublisher mail, IdentityProperties properties,
                           Clock clock, CustomerSites sites) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.oneTimeTokens = oneTimeTokens;
        this.sessions = sessions;
        this.mail = mail;
        this.properties = properties;
        this.clock = clock;
        this.sites = sites;
    }

    /**
     * Sends a reset link if the account exists. The caller always gets the same response
     * either way, so the endpoint cannot be used to discover which emails are registered. On a
     * dealer's website it looks for that site's customer, and the link leads back to the site.
     */
    @Transactional
    public void requestReset(String email, String site) {
        UUID siteId = sites.resolve(site).map(DealerSite::storeId).orElse(null);
        users.findByEmail(siteId, Emails.normalize(email))
                .filter(User::isActive)
                .ifPresent(user -> {
                    String token = oneTimeTokens.issue(user.getId(), OneTimeToken.Purpose.PASSWORD_RESET,
                            properties.resetTokenTtl());
                    mail.publishEvent(new IdentityMail.ResetPassword(user.getEmail(), user.getFirstName(),
                            user.getSiteHandle(), sites.linkBase(user) + "/reset-password?token=" + token));
                });
    }

    /** Sets a new password from a reset link and signs out every device. */
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        UUID userId = oneTimeTokens.redeem(rawToken, OneTimeToken.Purpose.PASSWORD_RESET);
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
        PasswordPolicy.check(newPassword, user.getEmail());
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        // Receiving the link proves control of the mailbox.
        user.verifyEmail(clock.instant());
        sessions.endAllSessions(userId);
        mail.publishEvent(new IdentityMail.PasswordChanged(user.getEmail(), user.getFirstName(), user.getSiteHandle(),
                sites.linkBase(user) + "/forgot-password"));
    }

    /** Changes the password while signed in; other devices are signed out, this one stays. */
    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword, String currentRefreshToken) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
        if (!user.hasPassword()) {
            throw new BusinessRuleException("NO_PASSWORD_SET",
                    "This account signs in with Google. Use \"Forgot password\" to add a password.");
        }
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            // 400, not 401: a 401 would make the client think its access token expired.
            throw new BadRequestException("INVALID_CURRENT_PASSWORD", "Your current password is incorrect");
        }
        PasswordPolicy.check(newPassword, user.getEmail());
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        sessions.endOtherSessions(userId, currentRefreshToken);
        mail.publishEvent(new IdentityMail.PasswordChanged(user.getEmail(), user.getFirstName(), user.getSiteHandle(),
                sites.linkBase(user) + "/forgot-password"));
    }
}
