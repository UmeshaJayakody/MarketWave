package com.marketwave.rental.domain.event;

import java.time.LocalDate;
import java.util.UUID;

/** A traveller asked the bus for their trip; the operator quotes or declines. */
public record TripRequested(UUID busId, UUID requestId, UUID ownerId, String busName, String travellerName, String tripTitle,
                            LocalDate startsOn, LocalDate endsOn, int groupSize, int distanceKm) implements TripEvent {
}
