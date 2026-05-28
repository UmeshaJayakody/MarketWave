package com.marketwave.identity.infrastructure.security;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.identity.application.IdentityProperties;
import com.marketwave.identity.application.port.JwkSetProvider;
import com.marketwave.identity.domain.SigningKey;
import com.marketwave.identity.domain.SigningKeyRepository;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Manages the RSA keys that sign access tokens.
 * <ul>
 *   <li>Keys live in the database so every identity-service replica signs with the same key
 *       and serves the same JWKS (keys generated in memory would differ per instance).</li>
 *   <li>Rotation: a new key is created every {@code rotation-interval}. The previous key stays
 *       in the JWKS until every token it signed has expired, then it is retired. Clients
 *       pick the right key by the token's {@code kid} header, so rotation is invisible to them.</li>
 *   <li>Each replica reloads keys every minute, so a rotation done by one replica (the
 *       ShedLock leader) reaches the others without coordination.</li>
 * </ul>
 */
public class SigningKeyService implements JwkSetProvider {

    private static final Logger log = LoggerFactory.getLogger(SigningKeyService.class);
    private static final Duration RETIREMENT_MARGIN = Duration.ofMinutes(5);

    private final SigningKeyRepository repository;
    private final KeyEncryptor encryptor;
    private final TransactionTemplate transactions;
    private final IdentityProperties properties;
    private final Clock clock;

    /** Newest first; index 0 signs new tokens. Replaced atomically on reload. */
    private volatile List<RSAKey> keys = List.of();

    public SigningKeyService(SigningKeyRepository repository, KeyEncryptor encryptor, TransactionTemplate transactions,
                             IdentityProperties properties, Clock clock) {
        this.repository = repository;
        this.encryptor = encryptor;
        this.transactions = transactions;
        this.properties = properties;
        this.clock = clock;
    }

    @PostConstruct
    void initialize() {
        transactions.executeWithoutResult(status -> {
            if (repository.findByRetiredAtIsNullOrderByCreatedAtDesc().isEmpty()) {
                SigningKey key = generate();
                repository.save(key);
                log.info("Generated initial token signing key {}", key.getKid());
            }
        });
        reload();
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
    public void reload() {
        keys = repository.findByRetiredAtIsNullOrderByCreatedAtDesc().stream().map(this::toRsaKey).toList();
    }

    /** Creates a new key when the active one is older than the rotation interval and retires keys nobody needs. */
    public void rotateIfDue() {
        transactions.executeWithoutResult(status -> {
            Instant now = clock.instant();
            List<SigningKey> live = repository.findByRetiredAtIsNullOrderByCreatedAtDesc();
            if (live.isEmpty() || live.getFirst().getCreatedAt().plus(properties.keys().rotationInterval()).isBefore(now)) {
                SigningKey key = generate();
                repository.save(key);
                log.info("Rotated token signing key; new key {}", key.getKid());
                live = repository.findByRetiredAtIsNullOrderByCreatedAtDesc();
            }
            // A key can go once a newer key has been signing for longer than any token lives.
            Duration safeAfter = properties.accessTokenTtl().plus(RETIREMENT_MARGIN);
            for (int i = 1; i < live.size(); i++) {
                Instant replacedAt = live.get(i - 1).getCreatedAt();
                if (replacedAt.plus(safeAfter).isBefore(now)) {
                    live.get(i).retire(now);
                    log.info("Retired token signing key {}", live.get(i).getKid());
                }
            }
        });
        reload();
    }

    public RSAKey activeKey() {
        List<RSAKey> current = keys;
        if (current.isEmpty()) {
            throw new IllegalStateException("No signing key loaded");
        }
        return current.getFirst();
    }

    public JWKSet publicKeys() {
        return new JWKSet(keys.stream().<JWK>map(RSAKey::toPublicJWK).toList());
    }

    @Override
    public Map<String, Object> publicJwkSet() {
        return publicKeys().toJSONObject(true);
    }

    private SigningKey generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            return new SigningKey(
                    UuidV7.generate().toString(),
                    JWSAlgorithm.RS256.getName(),
                    Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()),
                    encryptor.encrypt(pair.getPrivate().getEncoded()),
                    clock.instant());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not generate RSA key pair", e);
        }
    }

    private RSAKey toRsaKey(SigningKey key) {
        try {
            KeyFactory factory = KeyFactory.getInstance("RSA");
            RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
                    new X509EncodedKeySpec(Base64.getDecoder().decode(key.getPublicKey())));
            RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(
                    new PKCS8EncodedKeySpec(encryptor.decrypt(key.getPrivateKeyEncrypted())));
            return new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyID(key.getKid())
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .build();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Stored signing key " + key.getKid() + " is unreadable", e);
        }
    }
}
