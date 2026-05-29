package com.marketwave.identity.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.ConflictException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.identity.domain.Countries;
import com.marketwave.identity.domain.Emails;
import com.marketwave.identity.domain.PasswordPolicy;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import com.marketwave.identity.domain.event.UserRegistered;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    public record RegisterCommand(String email, String password, String firstName, String lastName, String phone,
                                  String country, String city, boolean seller) {
    }

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerification;
    private final SessionService sessions;
    private final DomainEventPublisher events;

    public RegistrationService(UserRepository users, PasswordEncoder passwordEncoder,
                               EmailVerificationService emailVerification, SessionService sessions,
                               DomainEventPublisher events) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.emailVerification = emailVerification;
        this.sessions = sessions;
        this.events = events;
    }

    /**
     * Creates the account, publishes {@code UserRegistered} through the outbox, queues the
     * verification email and signs the user in: one transaction, so either all of it happens
     * or none of it does.
     */
    @Transactional
    public AuthResult register(RegisterCommand command, ClientInfo client) {
        String email = Emails.normalize(command.email());
        if (!Countries.isSupported(command.country())) {
            throw new BadRequestException("UNSUPPORTED_COUNTRY", "MarketWave is not available in this country yet");
        }
        PasswordPolicy.check(command.password(), email);
        if (users.existsByEmail(email)) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED",
                    "An account with this email already exists. Sign in or reset your password.");
        }

        User user = User.register(email, passwordEncoder.encode(command.password()), command.firstName(),
                command.lastName(), command.phone(), command.country(), command.city(), command.seller());
        users.save(user);

        events.publish(Topics.IDENTITY_EVENTS, new UserRegistered(user.getId(), user.getEmail(), user.displayName(),
                user.getCountry(), user.getCity(), UserView.roleNames(user), false, user.getCreatedAt()));
        emailVerification.sendVerificationEmail(user);
        return sessions.startSession(user, client);
    }
}
