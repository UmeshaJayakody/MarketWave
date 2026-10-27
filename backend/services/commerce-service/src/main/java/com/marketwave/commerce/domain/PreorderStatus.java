package com.marketwave.commerce.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Where a registration stands. ACTIVE people move through the ad's stages; reaching the last
 * one completes it. Cancelled (by the buyer) and removed (by the dealer) registrations free
 * their place.
 */
public enum PreorderStatus {

    ACTIVE, COMPLETED, CANCELLED, REMOVED;

    /** The registrations that take one of the ad's places. */
    public static final Set<PreorderStatus> HOLDING_A_PLACE = EnumSet.of(ACTIVE, COMPLETED);

    public boolean holdsPlace() {
        return HOLDING_A_PLACE.contains(this);
    }
}
