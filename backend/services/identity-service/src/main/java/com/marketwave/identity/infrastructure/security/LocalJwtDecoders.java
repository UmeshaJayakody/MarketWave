package com.marketwave.identity.infrastructure.security;

import com.marketwave.identity.application.IdentityProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.util.List;

/**
 * identity-service verifies access tokens against its own keys in memory instead of calling
 * its own JWKS endpoint over HTTP like the other services do. Same checks as theirs:
 * RS256 signature by a published key, issuer, audience, expiry.
 */
public final class LocalJwtDecoders {

    private LocalJwtDecoders() {
    }

    public static JwtDecoder create(SigningKeyService signingKeys, IdentityProperties properties) {
        JWKSource<SecurityContext> localKeys = (selector, context) -> selector.select(signingKeys.publicKeys());
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, localKeys));
        processor.setJWTClaimsSetVerifier((claims, context) -> {
            // Claims are checked by Spring's validators below.
        });

        NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        audience -> audience != null && audience.contains(properties.audience()))));
        return decoder;
    }
}
