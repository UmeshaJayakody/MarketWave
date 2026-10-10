package com.marketwave.identity.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.error.RateLimitedException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.identity.application.mail.IdentityMail;
import com.marketwave.identity.domain.OneTimeToken;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import com.marketwave.identity.domain.event.UserEmailVerified;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

@Service
public class EmailVerificationService {

    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final UserRepository users;
    private final OneTimeTokenService oneTimeTokens;
    private final ApplicationEventPublisher mail;
    private final DomainEventPublisher events;
    private final IdentityProperties properties;
    private final Clock clock;
    private final CustomerSites sites;

    public EmailVerificationService(UserRepository users, OneTimeTokenService oneTimeTokens,
                                    ApplicationEventPublisher mail, DomainEventPublisher events,
                                    IdentityProperties properties, Clock clock, CustomerSites sites) {
        this.users = users;
        this.oneTimeTokens = oneTimeTokens;
        this.mail = mail;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
        this.sites = sites;
    }

    /**
     * Creates a verification link and queues the email (sent after the transaction commits). A
     * dealer website's customer gets a link to that site.
     */
    @Transactional
    public void sendVerificationEmail(User user) {
        String token = oneTimeTokens.issue(user.getId(), OneTimeToken.Purpose.EMAIL_VERIFICATION,
                properties.verificationTokenTtl());
        mail.publishEvent(new IdentityMail.VerifyEmail(user.getEmail(), user.getFirstName(), user.getSiteHandle(),
                sites.linkBase(user) + "/verify-email?token=" + token));
    }

    @Transactional
    public UserView verify(String rawToken) {
        UUID userId = oneTimeTokens.redeem(rawToken, OneTimeToken.Purpose.EMAIL_VERIFICATION);
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
        if (!user.isEmailVerified()) {
            user.verifyEmail(clock.instant());
            events.publish(Topics.IDENTITY_EVENTS, new UserEmailVerified(user.getId(), user.getEmail()));
        }
        return UserView.of(user);
    }

    @Transactional
    public void resend(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
        if (user.isEmailVerified()) {
            throw new BusinessRuleException("EMAIL_ALREADY_VERIFIED", "Your email is already verified");
        }
        oneTimeTokens.lastIssuedAt(userId, OneTimeToken.Purpose.EMAIL_VERIFICATION)
                .filter(issuedAt -> issuedAt.plus(RESEND_COOLDOWN).isAfter(clock.instant()))
                .ifPresent(issuedAt -> {
                    throw new RateLimitedException("RESEND_TOO_SOON", "Please wait a minute before requesting another email");
                });
        sendVerificationEmail(user);
    }
}
