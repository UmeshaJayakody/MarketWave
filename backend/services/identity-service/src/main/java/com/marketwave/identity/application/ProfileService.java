package com.marketwave.identity.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.events.Topics;
import com.marketwave.commons.events.outbox.DomainEventPublisher;
import com.marketwave.identity.domain.Countries;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserRepository;
import com.marketwave.identity.domain.event.UserProfileUpdated;
import com.marketwave.identity.domain.event.UserRolesChanged;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ProfileService {

    public record UpdateProfileCommand(String firstName, String lastName, String phone, String country, String city,
                                       String avatarUrl) {
    }

    public record UpdateSettingsCommand(String language, String currency, String theme, boolean emailNotifications,
                                        boolean marketingEmails) {
    }

    /** What anyone may see about a seller: no email or phone. */
    public record PublicProfile(UUID id, String displayName, String avatarUrl, String country, String city,
                                Instant memberSince, boolean emailVerified, boolean seller) {
    }

    private final UserRepository users;
    private final DomainEventPublisher events;

    public ProfileService(UserRepository users, DomainEventPublisher events) {
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public UserView get(UUID userId) {
        return UserView.of(load(userId));
    }

    @Transactional(readOnly = true)
    public PublicProfile publicProfile(UUID userId) {
        User user = users.findById(userId).filter(User::isActive)
                .orElseThrow(() -> new NotFoundException("User", userId));
        return new PublicProfile(user.getId(), user.displayName(), user.getAvatarUrl(), user.getCountry(),
                user.getCity(), user.getCreatedAt(), user.isEmailVerified(),
                user.hasRole(com.marketwave.identity.domain.Role.SELLER));
    }

    @Transactional
    public UserView updateProfile(UUID userId, UpdateProfileCommand command) {
        if (!Countries.isSupported(command.country())) {
            throw new BadRequestException("UNSUPPORTED_COUNTRY", "MarketWave is not available in this country yet");
        }
        User user = load(userId);
        user.updateProfile(command.firstName(), command.lastName(), command.phone(), command.country(),
                command.city(), command.avatarUrl());
        events.publish(Topics.IDENTITY_EVENTS, new UserProfileUpdated(user.getId(), user.displayName(),
                user.getCountry(), user.getCity(), user.getAvatarUrl()));
        return UserView.of(user);
    }

    @Transactional
    public UserView updateSettings(UUID userId, UpdateSettingsCommand command) {
        User user = load(userId);
        user.getSettings().update(command.language(), command.currency(), command.theme(),
                command.emailNotifications(), command.marketingEmails());
        return UserView.of(user);
    }

    /** Any buyer can start selling. The client refreshes its access token to pick up the new role. */
    @Transactional
    public UserView becomeSeller(UUID userId) {
        User user = load(userId);
        if (user.becomeSeller()) {
            events.publish(Topics.IDENTITY_EVENTS, new UserRolesChanged(user.getId(), UserView.roleNames(user)));
        }
        return UserView.of(user);
    }

    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
    }
}
