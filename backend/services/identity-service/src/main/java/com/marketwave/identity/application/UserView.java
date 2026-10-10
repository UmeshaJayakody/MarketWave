package com.marketwave.identity.application;

import com.marketwave.identity.domain.Role;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.domain.UserSettings;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Read model of an account returned by use cases, so the JPA entity never leaves the service layer. */
public record UserView(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String displayName,
        String phone,
        String country,
        String city,
        String avatarUrl,
        Set<String> roles,
        String status,
        boolean emailVerified,
        Instant createdAt,
        Instant lastLoginAt,
        Settings settings,
        /* The store whose website this customer account belongs to; null for MarketWave accounts. */
        UUID site) {

    public record Settings(String language, String currency, String theme, boolean emailNotifications,
                           boolean marketingEmails) {

        static Settings of(UserSettings settings) {
            return new Settings(settings.language(), settings.currency(), settings.theme(),
                    settings.emailNotifications(), settings.marketingEmails());
        }
    }

    public static UserView of(User user) {
        return new UserView(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.displayName(),
                user.getPhone(),
                user.getCountry(),
                user.getCity(),
                user.getAvatarUrl(),
                roleNames(user),
                user.getStatus().name(),
                user.isEmailVerified(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                Settings.of(user.getSettings()),
                user.getSiteId());
    }

    static Set<String> roleNames(User user) {
        return user.getRoles().stream().map(Role::name).collect(Collectors.toUnmodifiableSet());
    }
}
