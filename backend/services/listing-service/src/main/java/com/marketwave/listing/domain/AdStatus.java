package com.marketwave.listing.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Lifecycle of an ad. Every allowed move is listed in {@link #TRANSITIONS}; anything else
 * is rejected, so no code path can, say, publish a rejected ad without another review.
 * <pre>
 *   DRAFT ─submit─▶ SUBMITTED ─slot granted─▶ PENDING_REVIEW ─approve─▶ ACTIVE ─▶ PAUSED / SOLD / EXPIRED
 *     │                │  └─no slot─▶ PAYMENT_REQUIRED                     │
 *     └─auto-blocked─▶ REJECTED ◀─reject─ PENDING_REVIEW      edit needing review ─▶ PENDING_REVIEW
 *   any state except REMOVED ─remove─▶ REMOVED (owner delete or moderator takedown)
 * </pre>
 */
public enum AdStatus {

    DRAFT,
    /** Waiting for an ad slot (free quota or paid) to be reserved. */
    SUBMITTED,
    PAYMENT_REQUIRED,
    PENDING_REVIEW,
    ACTIVE,
    PAUSED,
    SOLD,
    EXPIRED,
    REJECTED,
    REMOVED;

    private static final Map<AdStatus, Set<AdStatus>> TRANSITIONS = Map.of(
            DRAFT, EnumSet.of(SUBMITTED, REJECTED, REMOVED),
            SUBMITTED, EnumSet.of(PENDING_REVIEW, ACTIVE, PAYMENT_REQUIRED, DRAFT, REMOVED),
            PAYMENT_REQUIRED, EnumSet.of(SUBMITTED, DRAFT, REMOVED),
            PENDING_REVIEW, EnumSet.of(ACTIVE, REJECTED, DRAFT, REMOVED),
            ACTIVE, EnumSet.of(PAUSED, SOLD, EXPIRED, PENDING_REVIEW, REMOVED),
            PAUSED, EnumSet.of(ACTIVE, SOLD, EXPIRED, REMOVED),
            SOLD, EnumSet.of(REMOVED),
            EXPIRED, EnumSet.of(SUBMITTED, REMOVED),
            REJECTED, EnumSet.of(SUBMITTED, DRAFT, REMOVED),
            REMOVED, EnumSet.noneOf(AdStatus.class));

    public boolean canTransitionTo(AdStatus next) {
        return TRANSITIONS.get(this).contains(next);
    }

    /** States in which the owner may change the ad's content. */
    public boolean isEditable() {
        return switch (this) {
            case DRAFT, PAYMENT_REQUIRED, PENDING_REVIEW, ACTIVE, PAUSED, REJECTED -> true;
            case SUBMITTED, SOLD, EXPIRED, REMOVED -> false;
        };
    }

    /** Visible to everyone at its public URL (sold ads stay visible with a "sold" badge). */
    public boolean isPubliclyVisible() {
        return this == ACTIVE || this == SOLD;
    }

    /** Listed in search and feeds. */
    public boolean isLive() {
        return this == ACTIVE;
    }
}
