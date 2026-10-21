package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BadRequestException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Collects every problem with something the owner filled in, so the form can show them all at once. */
final class Checks {

    static final Pattern PHONE = Pattern.compile("^[+0-9 ()-]{7,30}$");
    static final Pattern URL = Pattern.compile("^https?://\\S{1,490}$");
    static final Pattern EMAIL = Pattern.compile("^[^@\\s]{1,64}@[^@\\s]{1,190}\\.[^@\\s]{2,}$");

    private final String code;
    private final String what;
    private final List<String> problems = new ArrayList<>();

    Checks(String code, String what) {
        this.code = code;
        this.what = what;
    }

    Checks check(boolean ok, String problem) {
        if (!ok) {
            problems.add(problem);
        }
        return this;
    }

    /** @throws BadRequestException with every problem in {@code violations} */
    void done() {
        if (!problems.isEmpty()) {
            throw new BadRequestException(code,
                    problems.size() == 1 ? "Check the " + what + ": " + problems.getFirst()
                            : "The " + what + " has " + problems.size() + " problems",
                    Map.of("violations", List.copyOf(problems)));
        }
    }

    static String text(String value) {
        return value == null ? "" : value.strip();
    }

    static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    static String blankToNull(String value) {
        return blank(value) ? null : value.strip();
    }

    static boolean phone(String value) {
        return value != null && PHONE.matcher(value.strip()).matches() && value.chars().filter(Character::isDigit).count() >= 7;
    }

    /** Within Sri Lanka, roughly: the pin must be on the island. */
    static boolean inSriLanka(double latitude, double longitude) {
        return latitude >= 5.8 && latitude <= 9.9 && longitude >= 79.5 && longitude <= 82.0;
    }
}
