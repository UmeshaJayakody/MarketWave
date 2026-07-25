package com.marketwave.commerce.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * A reservation's life, and who may move it where. Anything not listed is refused.
 * <pre>
 *   NEW ─seller─▶ CONTACTED ─seller─▶ ACCEPTED / REJECTED
 *    └──seller──▶ ACCEPTED / REJECTED
 *   NEW, CONTACTED, ACCEPTED ─buyer─▶ CANCELLED
 * </pre>
 */
public enum PreorderStatus {

    NEW, CONTACTED, ACCEPTED, REJECTED, CANCELLED;

    public enum Party { BUYER, SELLER }

    private static final Map<PreorderStatus, Set<PreorderStatus>> SELLER_MOVES = Map.of(
            NEW, EnumSet.of(CONTACTED, ACCEPTED, REJECTED),
            CONTACTED, EnumSet.of(ACCEPTED, REJECTED),
            ACCEPTED, EnumSet.noneOf(PreorderStatus.class),
            REJECTED, EnumSet.noneOf(PreorderStatus.class),
            CANCELLED, EnumSet.noneOf(PreorderStatus.class));

    private static final Map<PreorderStatus, Set<PreorderStatus>> BUYER_MOVES = Map.of(
            NEW, EnumSet.of(CANCELLED),
            CONTACTED, EnumSet.of(CANCELLED),
            ACCEPTED, EnumSet.of(CANCELLED),
            REJECTED, EnumSet.noneOf(PreorderStatus.class),
            CANCELLED, EnumSet.noneOf(PreorderStatus.class));

    public boolean canMoveTo(PreorderStatus next, Party by) {
        return (by == Party.SELLER ? SELLER_MOVES : BUYER_MOVES).get(this).contains(next);
    }

    /** Still being worked on: the buyer cannot open a second one for the same ad. */
    public boolean isOpen() {
        return this == NEW || this == CONTACTED || this == ACCEPTED;
    }
}
