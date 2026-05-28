package com.marketwave.identity.application;

import com.marketwave.identity.application.port.AccessTokenIssuer.IssuedAccessToken;

import java.time.Instant;

/**
 * Outcome of a sign-in or refresh: a short-lived access token for API calls and a
 * long-lived refresh token that the API layer puts in an httpOnly cookie.
 */
public record AuthResult(IssuedAccessToken accessToken, String refreshToken, Instant refreshExpiresAt, UserView user) {
}
