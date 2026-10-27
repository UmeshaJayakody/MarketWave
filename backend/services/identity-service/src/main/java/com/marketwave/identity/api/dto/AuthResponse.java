package com.marketwave.identity.api.dto;

import com.marketwave.identity.application.AuthResult;
import com.marketwave.identity.application.UserView;

import java.time.Instant;

/**
 * Returned by sign-in, registration and refresh. The refresh token is deliberately absent:
 * it travels only in an httpOnly cookie, out of reach of page JavaScript (and so of XSS).
 */
public record AuthResponse(String accessToken, String tokenType, Instant expiresAt, UserView user) {

    public static AuthResponse of(AuthResult result) {
        return new AuthResponse(result.accessToken().value(), "Bearer", result.accessToken().expiresAt(), result.user());
    }
}
