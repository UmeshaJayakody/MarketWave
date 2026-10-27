package com.marketwave.station.domain;

/**
 * A station shows on the map only when APPROVED. An admin approves each new station once;
 * after that the owner's edits go live straight away, and moderators can still suspend it.
 */
public enum StationStatus {
    /** Waiting for an admin's first look. */
    PENDING,
    APPROVED,
    /** Not approved, with the reason; the owner fixes it and sends it again. */
    REJECTED,
    /** Taken off the map by a moderator. */
    SUSPENDED
}
