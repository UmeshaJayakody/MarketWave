package com.marketwave.identity.application.port;

import com.marketwave.identity.domain.User;

import java.time.Instant;

/** Signs short-lived access tokens (JWT) for a user. Implemented with the active RSA key. */
public interface AccessTokenIssuer {

    record IssuedAccessToken(String value, Instant expiresAt) {
    }

    IssuedAccessToken issue(User user);
}
