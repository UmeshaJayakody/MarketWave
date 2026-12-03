package com.marketwave.assistant.domain;

import java.util.UUID;

/**
 * Who is asking. Signed in: their account, first name and token (the account tools call the
 * other services with it, so those decide what is theirs). Anonymous: a key made from the id
 * their browser keeps, which owns their chat. Either way the address the gateway worked out,
 * which the anonymous daily limit counts by (an id in the browser is too easy to throw away).
 */
public record Asker(UUID userId, String firstName, String token, String visitorKey, String address) {

    public static Asker signedIn(UUID userId, String displayName, String token, String address) {
        return new Asker(userId, firstName(displayName), token, null, address);
    }

    public static Asker anonymous(String visitorKey, String address) {
        return new Asker(null, null, null, visitorKey, address);
    }

    public boolean isSignedIn() {
        return userId != null;
    }

    /** What a daily limit counts by: the account, or the address. */
    public String limitKey() {
        return isSignedIn() ? "user:" + userId : "address:" + address;
    }

    private static String firstName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return null;
        }
        return displayName.strip().split("\\s+")[0];
    }
}
