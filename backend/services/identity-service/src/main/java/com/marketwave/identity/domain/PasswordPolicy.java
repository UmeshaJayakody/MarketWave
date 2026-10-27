package com.marketwave.identity.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Password rules, following NIST SP 800-63B: length matters more than character-class
 * gymnastics, and known-breached or guessable passwords are rejected outright.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;

    private static final Set<String> COMMON = Set.of(
            "password", "password1", "password123", "12345678", "123456789", "1234567890", "qwerty123",
            "qwertyuiop", "iloveyou", "11111111", "abc12345", "letmein1", "welcome1", "admin123",
            "marketwave", "marketwave1", "sri lanka", "srilanka1");

    private PasswordPolicy() {
    }

    /** All rule violations, empty when the password is acceptable. */
    public static List<String> violations(String password, String email) {
        List<String> violations = new ArrayList<>();
        if (password == null || password.length() < MIN_LENGTH) {
            violations.add("Use at least " + MIN_LENGTH + " characters");
            return violations;
        }
        if (password.length() > MAX_LENGTH) {
            violations.add("Use at most " + MAX_LENGTH + " characters");
        }
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            violations.add("Include at least one letter and one number");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (COMMON.contains(lower)) {
            violations.add("This password is too common");
        }
        String localPart = email == null ? "" : Emails.normalize(email).split("@")[0];
        if (localPart.length() >= 4 && lower.contains(localPart)) {
            violations.add("Do not include your email address");
        }
        return violations;
    }

    public static void check(String password, String email) {
        List<String> violations = violations(password, email);
        if (!violations.isEmpty()) {
            throw new BadRequestException("WEAK_PASSWORD", "Choose a stronger password: " + violations.getFirst(),
                    Map.of("violations", violations));
        }
    }
}
