package com.marketwave.listing.domain.moderation;

/** One thing automatic moderation noticed. BLOCK rejects the ad; FLAG sends it to a human. */
public record Finding(String code, Severity severity, String message) {

    public enum Severity {
        FLAG,
        BLOCK
    }

    public static Finding flag(String code, String message) {
        return new Finding(code, Severity.FLAG, message);
    }

    public static Finding block(String code, String message) {
        return new Finding(code, Severity.BLOCK, message);
    }
}
