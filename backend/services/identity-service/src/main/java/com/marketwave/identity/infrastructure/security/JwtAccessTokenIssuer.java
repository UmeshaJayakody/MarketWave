package com.marketwave.identity.infrastructure.security;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.identity.application.IdentityProperties;
import com.marketwave.identity.application.port.AccessTokenIssuer;
import com.marketwave.identity.domain.Role;
import com.marketwave.identity.domain.User;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Signs access tokens with the active RSA key (RS256). Claims:
 * {@code sub} = user ID, {@code roles}, {@code email}, {@code name}, {@code email_verified},
 * plus {@code iss}, {@code aud}, {@code iat}, {@code exp} and a unique {@code jti}. A dealer
 * website's customer also gets {@code site}: the store the account belongs to.
 * The {@code kid} header tells verifiers which JWKS key to use.
 */
public class JwtAccessTokenIssuer implements AccessTokenIssuer {

    private final SigningKeyService signingKeys;
    private final IdentityProperties properties;
    private final Clock clock;
    private final Map<String, JwtEncoder> encodersByKid = new ConcurrentHashMap<>();

    public JwtAccessTokenIssuer(SigningKeyService signingKeys, IdentityProperties properties, Clock clock) {
        this.signingKeys = signingKeys;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public IssuedAccessToken issue(User user) {
        RSAKey key = signingKeys.activeKey();
        JwtEncoder encoder = encodersByKid.computeIfAbsent(key.getKeyID(),
                kid -> new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key))));

        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .audience(List.of(properties.audience()))
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(UuidV7.generate().toString())
                .claim("email", user.getEmail())
                .claim("name", user.displayName())
                .claim("email_verified", user.isEmailVerified())
                .claim("roles", user.getRoles().stream().map(Role::name).sorted().toList());
        if (user.isCustomer()) {
            claims.claim("site", user.getSiteId().toString());
        }
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build();

        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new IssuedAccessToken(token, expiresAt);
    }
}
