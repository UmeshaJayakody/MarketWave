package com.marketwave.rental.domain.event;

import java.util.UUID;

/** The traveller withdrew the request (or confirmed another bus). */
public record TripWithdrawn(UUID busId, UUID requestId, UUID ownerId, String busName, String tripTitle, String travellerName,
                            boolean wasConfirmed) implements TripEvent {
}
