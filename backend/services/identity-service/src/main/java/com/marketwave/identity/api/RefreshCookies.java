package com.marketwave.identity.api;

import com.marketwave.identity.application.IdentityProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;

/**
 * The refresh-token cookie:
 * <ul>
 *   <li>{@code HttpOnly}: page scripts cannot read it, so an XSS bug cannot steal sessions;</li>
 *   <li>{@code SameSite=Strict}: other sites cannot make the browser send it (CSRF);</li>
 *   <li>{@code Path=/api/v1/auth}: sent only to the auth endpoints, not with every API call;</li>
 *   <li>{@code Secure} in production (HTTPS only).</li>
 * </ul>
 */
@Component
public class RefreshCookies {

    private final IdentityProperties.RefreshCookie config;
    private final Clock clock;

    public RefreshCookies(IdentityProperties properties, Clock clock) {
        this.config = properties.refreshCookie();
        this.clock = clock;
    }

    public ResponseCookie issue(String refreshToken, Instant expiresAt) {
        return base(refreshToken).maxAge(Duration.between(clock.instant(), expiresAt)).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    public Optional<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> config.name().equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> !value.isBlank())
                .findFirst();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(config.name(), value)
                .httpOnly(true)
                .secure(config.secure())
                .sameSite("Strict")
                .path(config.path());
    }
}
