package com.marketwave.rental.domain;

/**
 * PENDING until an admin approves it once; REJECTED with a reason (the owner fixes it and sends
 * it again); SUSPENDED by staff; PAUSED by the owner, who takes it off the search for a while.
 */
public enum VehicleStatus {
    PENDING, APPROVED, REJECTED, SUSPENDED, PAUSED
}
