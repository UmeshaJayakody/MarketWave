package com.marketwave.identity.domain;

import java.util.EnumSet;
import java.util.Set;

/** Platform roles, carried in the access token's {@code roles} claim. */
public enum Role {
    BUYER,
    SELLER,
    MODERATOR,
    ADMIN,
    /** A customer of one dealer's website; never combined with the others. */
    CUSTOMER;

    /** The roles a MarketWave account can hold. */
    public static Set<Role> marketplace() {
        return EnumSet.of(BUYER, SELLER, MODERATOR, ADMIN);
    }
}
