package com.marketwave.identity.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * {@code marketwave.identity.*}: token lifetimes, security limits, keys, cookie and integration settings.
 * {@code siteUrl} is a dealer website's address with {@code {handle}} in it, for links in its customers' emails.
 */
@ConfigurationProperties("marketwave.identity")
public record IdentityProperties(
        String issuer,
        String audience,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Duration sessionMaxAge,
        Duration refreshReuseGrace,
        Duration verificationTokenTtl,
        Duration resetTokenTtl,
        int maxFailedLogins,
        Duration lockDuration,
        String frontendUrl,
        String siteUrl,
        String mailFrom,
        Keys keys,
        RefreshCookie refreshCookie,
        Google google,
        BootstrapAdmin bootstrapAdmin) {

    public record Keys(String encryptionSecret, Duration rotationInterval) {
    }

    public record RefreshCookie(String name, String path, boolean secure) {
    }

    public record Google(String clientId) {

        public boolean enabled() {
            return clientId != null && !clientId.isBlank();
        }
    }

    public record BootstrapAdmin(String email, String password) {

        public boolean enabled() {
            return email != null && !email.isBlank() && password != null && !password.isBlank();
        }
    }
}
