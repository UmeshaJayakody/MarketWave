package com.marketwave.identity.application.port;

/** Verifies a Google Sign-In ID token (signature, issuer, audience, expiry) and returns its claims. */
public interface GoogleIdTokenVerifier {

    record GoogleProfile(String subject, String email, boolean emailVerified, String givenName, String familyName,
                         String pictureUrl) {
    }

    /** @throws com.marketwave.commons.core.error.UnauthorizedException if the token is not valid */
    GoogleProfile verify(String idToken);
}
