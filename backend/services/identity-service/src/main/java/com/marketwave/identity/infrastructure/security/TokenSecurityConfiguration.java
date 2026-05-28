package com.marketwave.identity.infrastructure.security;

import com.marketwave.identity.application.IdentityProperties;
import com.marketwave.identity.domain.SigningKeyRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class TokenSecurityConfiguration {

    /** bcrypt by default; the {id} prefix in stored hashes lets the algorithm be upgraded later. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    KeyEncryptor keyEncryptor(IdentityProperties properties) {
        return new KeyEncryptor(properties.keys().encryptionSecret());
    }

    @Bean
    SigningKeyService signingKeyService(SigningKeyRepository repository, KeyEncryptor encryptor,
                                        TransactionTemplate transactionTemplate, IdentityProperties properties,
                                        Clock clock) {
        return new SigningKeyService(repository, encryptor, transactionTemplate, properties, clock);
    }

    @Bean
    JwtAccessTokenIssuer jwtAccessTokenIssuer(SigningKeyService signingKeys, IdentityProperties properties, Clock clock) {
        return new JwtAccessTokenIssuer(signingKeys, properties, clock);
    }

    /** Replaces the resource server's JWKS-over-HTTP decoder (Spring Boot backs off when this bean exists). */
    @Bean
    JwtDecoder jwtDecoder(SigningKeyService signingKeys, IdentityProperties properties) {
        return LocalJwtDecoders.create(signingKeys, properties);
    }

    @Bean
    SigningKeyRotationJob signingKeyRotationJob(SigningKeyService signingKeys) {
        return new SigningKeyRotationJob(signingKeys);
    }

    /** Hourly check; only the ShedLock leader among the replicas performs it. */
    public static class SigningKeyRotationJob {

        private final SigningKeyService signingKeys;

        SigningKeyRotationJob(SigningKeyService signingKeys) {
            this.signingKeys = signingKeys;
        }

        @Scheduled(cron = "0 7 * * * *")
        @SchedulerLock(name = "signing-key-rotation", lockAtMostFor = "PT5M")
        public void rotate() {
            signingKeys.rotateIfDue();
        }
    }
}
