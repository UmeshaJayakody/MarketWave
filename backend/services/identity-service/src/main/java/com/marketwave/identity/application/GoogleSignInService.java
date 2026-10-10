package com.marketwave.identity.application;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.ForbiddenException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.error.UnauthorizedException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.identity.application.port.GoogleIdTokenVerifier;
import com.marketwave.identity.application.port.GoogleIdTokenVerifier.GoogleProfile;
import com.marketwave.identity.domain.Countries;
import com.marketwave.identity.domain.Emails;
import com.marketwave.identity.domain.OAuthIdentity;
import com.marketwave.identity.domain.OAuthIdentityRepository;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import com.marketwave.identity.domain.event.UserRegistered;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

/**
 * Google sign-in. The browser obtains an ID token from Google Identity Services and posts it
 * here; the token is verified against Google's public keys (no redirect flow through the
 * gateway). A Google identity is linked to an existing account only when Google says the
 * email is verified, otherwise anyone could claim someone else's account by email.
 */
@Service
public class GoogleSignInService {

    private final ObjectProvider<GoogleIdTokenVerifier> verifier;
    private final OAuthIdentityRepository identities;
    private final UserRepository users;
    private final SessionService sessions;
    private final DomainEventPublisher events;
    private final Clock clock;

    public GoogleSignInService(ObjectProvider<GoogleIdTokenVerifier> verifier, OAuthIdentityRepository identities,
                               UserRepository users, SessionService sessions, DomainEventPublisher events,
                               Clock clock) {
        this.verifier = verifier;
        this.identities = identities;
        this.users = users;
        this.sessions = sessions;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public AuthResult signIn(String idToken, String countryHint, ClientInfo client) {
        GoogleIdTokenVerifier googleVerifier = verifier.getIfAvailable();
        if (googleVerifier == null) {
            throw new BusinessRuleException("GOOGLE_SIGN_IN_DISABLED", "Google sign-in is not enabled");
        }
        GoogleProfile profile = googleVerifier.verify(idToken);

        Optional<OAuthIdentity> linked = identities.findByProviderAndSubject(OAuthIdentity.GOOGLE, profile.subject());
        User user = linked
                .map(identity -> users.findById(identity.getUserId())
                        .orElseThrow(() -> new NotFoundException("User", identity.getUserId())))
                .orElseGet(() -> linkOrCreate(profile, countryHint));

        if (!user.isActive()) {
            throw new ForbiddenException("ACCOUNT_SUSPENDED", "This account has been suspended. Contact support.");
        }
        user.recordSuccessfulLogin(clock.instant());
        return sessions.startSession(user, client);
    }

    private User linkOrCreate(GoogleProfile profile, String countryHint) {
        if (!profile.emailVerified() || profile.email() == null) {
            throw new UnauthorizedException("GOOGLE_EMAIL_NOT_VERIFIED", "Your Google email address is not verified");
        }
        // Google sign-in is MarketWave's own; dealer websites' customers use email and password.
        User user = users.findByEmail(null, Emails.normalize(profile.email()))
                .map(existing -> {
                    existing.verifyEmail(clock.instant());
                    return existing;
                })
                .orElseGet(() -> createUser(profile, countryHint));
        identities.save(new OAuthIdentity(user.getId(), OAuthIdentity.GOOGLE, profile.subject(), profile.email()));
        return user;
    }

    private User createUser(GoogleProfile profile, String countryHint) {
        String country = Countries.isSupported(countryHint) ? countryHint : "LK";
        String firstName = profile.givenName() == null || profile.givenName().isBlank()
                ? profile.email().split("@")[0] : profile.givenName();
        User user = User.registerFromGoogle(profile.email(), firstName, profile.familyName(), profile.pictureUrl(),
                country, clock.instant());
        users.save(user);
        events.publish(Topics.IDENTITY_EVENTS, new UserRegistered(user.getId(), user.getEmail(), user.displayName(),
                user.getCountry(), user.getCity(), UserView.roleNames(user), true, user.getCreatedAt(), null, null));
        return user;
    }
}
