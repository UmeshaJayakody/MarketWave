package com.marketwave.identity.infrastructure.google;

import com.marketwave.commons.core.error.UnauthorizedException;
import com.marketwave.identity.application.IdentityProperties;
import com.marketwave.identity.application.port.GoogleIdTokenVerifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Verifies Google ID tokens against Google's published keys. Only created when a Google
 * client ID is configured; the decoder is private (not a bean) so it never replaces the
 * service's own access-token decoder.
 */
@Component
@ConditionalOnExpression("'${marketwave.identity.google.client-id:}' != ''")
public class NimbusGoogleIdTokenVerifier implements GoogleIdTokenVerifier {

    private static final String GOOGLE_JWKS = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> GOOGLE_ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    private final NimbusJwtDecoder decoder;

    public NimbusGoogleIdTokenVerifier(IdentityProperties properties) {
        String clientId = properties.google().clientId();
        this.decoder = NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWKS).build();
        this.decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<String>(JwtClaimNames.ISS, GOOGLE_ISSUERS::contains),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(clientId))));
    }

    @Override
    public GoogleProfile verify(String idToken) {
        try {
            Jwt jwt = decoder.decode(idToken);
            Boolean verified = jwt.getClaimAsBoolean("email_verified");
            return new GoogleProfile(
                    jwt.getSubject(),
                    jwt.getClaimAsString("email"),
                    Boolean.TRUE.equals(verified),
                    jwt.getClaimAsString("given_name"),
                    jwt.getClaimAsString("family_name"),
                    jwt.getClaimAsString("picture"));
        } catch (JwtException e) {
            throw new UnauthorizedException("INVALID_GOOGLE_TOKEN", "Google sign-in failed. Please try again.");
        }
    }
}
