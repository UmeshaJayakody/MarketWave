package com.marketwave.identity.domain;

import com.marketwave.commons.core.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"Colombo2026", "correct horse battery 9", "s3cure-enough"})
    void acceptsReasonablePasswords(String password) {
        assertThat(PasswordPolicy.violations(password, "rajiv@example.com")).isEmpty();
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = ';', value = {
            "short1;Use at least 8 characters",
            "onlyletters;Include at least one letter and one number",
            "1234567890123;Include at least one letter and one number",
            "Password123;This password is too common",
            "rajiv2026x;Do not include your email address",
    })
    void rejectsWeakPasswords(String password, String expectedViolation) {
        assertThat(PasswordPolicy.violations(password, "rajiv@example.com")).contains(expectedViolation);
    }

    @Test
    void checkThrowsWithAllViolationsAsDetails() {
        assertThatThrownBy(() -> PasswordPolicy.check("password123", "x@example.com"))
                .isInstanceOf(BadRequestException.class)
                .satisfies(e -> {
                    BadRequestException error = (BadRequestException) e;
                    assertThat(error.code()).isEqualTo("WEAK_PASSWORD");
                    assertThat(error.details()).containsKey("violations");
                });
    }
}
