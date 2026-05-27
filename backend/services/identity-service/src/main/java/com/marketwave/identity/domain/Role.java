package com.marketwave.identity.domain;

/** Platform roles, carried in the access token's {@code roles} claim. */
public enum Role {
    BUYER,
    SELLER,
    MODERATOR,
    ADMIN
}
