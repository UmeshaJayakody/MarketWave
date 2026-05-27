package com.marketwave.identity.domain;

public enum UserStatus {
    ACTIVE,
    /** Blocked by a moderator: cannot sign in, existing sessions are revoked. */
    SUSPENDED
}
