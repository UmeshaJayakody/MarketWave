package com.marketwave.commons.security;

/** Platform-wide roles carried in the JWT {@code roles} claim. Dealer staff roles live in site-service. */
public final class Roles {

    public static final String BUYER = "BUYER";
    public static final String SELLER = "SELLER";
    public static final String MODERATOR = "MODERATOR";
    public static final String ADMIN = "ADMIN";

    private Roles() {
    }
}
