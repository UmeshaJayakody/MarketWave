package com.marketwave.identity.infrastructure;

import com.marketwave.identity.infrastructure.security.KeyEncryptor;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KeyEncryptorTest {

    private final KeyEncryptor encryptor = new KeyEncryptor("an-encryption-secret-of-at-least-32-chars");
    private final byte[] secret = "private key bytes".getBytes(StandardCharsets.UTF_8);

    @Test
    void roundTrips() {
        assertThat(encryptor.decrypt(encryptor.encrypt(secret))).isEqualTo(secret);
    }

    @Test
    void sameInputEncryptsDifferentlyEachTime() {
        assertThat(encryptor.encrypt(secret)).isNotEqualTo(encryptor.encrypt(secret));
    }

    @Test
    void wrongSecretCannotDecrypt() {
        String encrypted = encryptor.encrypt(secret);
        KeyEncryptor other = new KeyEncryptor("a-different-secret-that-is-32-chars-long");

        assertThatThrownBy(() -> other.decrypt(encrypted)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void tamperedCiphertextIsDetected() {
        byte[] data = Base64.getDecoder().decode(encryptor.encrypt(secret));
        data[data.length - 1] ^= 0x01;

        assertThatThrownBy(() -> encryptor.decrypt(Base64.getEncoder().encodeToString(data)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsShortSecrets() {
        assertThatThrownBy(() -> new KeyEncryptor("too-short")).isInstanceOf(IllegalArgumentException.class);
    }
}
