package com.marketwave.identity.infrastructure;

import com.marketwave.identity.application.IdentityProperties;
import com.marketwave.identity.application.TestFixtures;
import com.marketwave.identity.application.port.AccessTokenIssuer.IssuedAccessToken;
import com.marketwave.identity.domain.SigningKey;
import com.marketwave.identity.domain.SigningKeyRepository;
import com.marketwave.identity.domain.User;
import com.marketwave.identity.infrastructure.security.JwtAccessTokenIssuer;
import com.marketwave.identity.infrastructure.security.KeyEncryptor;
import com.marketwave.identity.infrastructure.security.LocalJwtDecoders;
import com.marketwave.identity.infrastructure.security.SigningKeyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Issues real RS256 tokens and verifies them with the decoder the service itself uses. */
class AccessTokenRoundTripTest {

    private final List<SigningKey> stored = new ArrayList<>();
    private final IdentityProperties properties = TestFixtures.properties();
    private final MutableClock clock = new MutableClock(Instant.now());

    private SigningKeyService signingKeys;
    private JwtAccessTokenIssuer issuer;
    private JwtDecoder decoder;

    @BeforeEach
    void setUp() {
        SigningKeyRepository repository = mock(SigningKeyRepository.class);
        when(repository.findByRetiredAtIsNullOrderByCreatedAtDesc()).thenAnswer(invocation -> stored.stream()
                .filter(key -> key.getRetiredAt() == null)
                .sorted(Comparator.comparing(SigningKey::getCreatedAt).reversed())
                .toList());
        when(repository.save(any(SigningKey.class))).thenAnswer(invocation -> {
            stored.add(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        signingKeys = new SigningKeyService(repository, new KeyEncryptor(properties.keys().encryptionSecret()),
                new TransactionTemplate(transactionManager), properties, clock);
        signingKeys.rotateIfDue(); // no key yet, so this creates the first one
        issuer = new JwtAccessTokenIssuer(signingKeys, properties, clock);
        decoder = LocalJwtDecoders.create(signingKeys, properties);
    }

    @Test
    void tokenCarriesIdentityClaimsAndKeyId() {
        User user = TestFixtures.user();
        user.becomeSeller();

        IssuedAccessToken issued = issuer.issue(user);
        Jwt jwt = decoder.decode(issued.value());

        assertThat(jwt.getSubject()).isEqualTo(user.getId().toString());
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("BUYER", "SELLER");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("rajiv@example.com");
        assertThat(jwt.getAudience()).containsExactly("marketwave-api");
        assertThat(jwt.getHeaders()).containsEntry("kid", signingKeys.activeKey().getKeyID());
        assertThat(issued.expiresAt()).isEqualTo(clock.instant().plus(properties.accessTokenTtl()));
    }

    @Test
    void jwksPublishesOnlyPublicKeyMaterial() {
        Map<String, Object> jwks = signingKeys.publicJwkSet();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> keys = (List<Map<String, Object>>) jwks.get("keys");
        assertThat(keys).hasSize(1).allSatisfy(key -> {
            assertThat(key).containsKeys("kid", "n", "e").containsEntry("kty", "RSA");
            assertThat(key).doesNotContainKeys("d", "p", "q");
        });
    }

    @Test
    void rotationKeepsOldTokensValidUntilTheyExpire() {
        String issuedBeforeRotation = issuer.issue(TestFixtures.user()).value();
        String oldKid = signingKeys.activeKey().getKeyID();

        clock.advance(properties.keys().rotationInterval().plusMinutes(1));
        signingKeys.rotateIfDue();

        assertThat(signingKeys.activeKey().getKeyID()).isNotEqualTo(oldKid);
        assertThat(signingKeys.publicKeys().getKeys()).hasSize(2);
        // Verification itself uses the real time; only key bookkeeping uses the test clock.
        assertThat(decoder.decode(issuedBeforeRotation).getHeaders()).containsEntry("kid", oldKid);

        clock.advance(properties.accessTokenTtl().plus(Duration.ofMinutes(10)));
        signingKeys.rotateIfDue();

        assertThat(signingKeys.publicKeys().getKeys()).hasSize(1);
    }

    @Test
    void tokenForAnotherAudienceIsRejected() {
        IdentityProperties otherAudience = new IdentityProperties(properties.issuer(), "someone-else",
                properties.accessTokenTtl(), properties.refreshTokenTtl(), properties.sessionMaxAge(),
                properties.refreshReuseGrace(), properties.verificationTokenTtl(), properties.resetTokenTtl(),
                properties.maxFailedLogins(), properties.lockDuration(), properties.frontendUrl(),
                properties.siteUrl(), properties.mailFrom(), properties.keys(), properties.refreshCookie(), properties.google(),
                properties.bootstrapAdmin());
        String token = new JwtAccessTokenIssuer(signingKeys, otherAudience, clock).issue(TestFixtures.user()).value();

        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtValidationException.class);
    }

    /** A clock tests can move forward. */
    static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
