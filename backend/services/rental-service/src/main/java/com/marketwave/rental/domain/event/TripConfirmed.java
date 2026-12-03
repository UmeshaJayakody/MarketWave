package com.marketwave.rental.domain.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The traveller took the quote: the bus is booked for the trip's days. */
public record TripConfirmed(UUID busId, UUID requestId, UUID ownerId, String busName, String tripTitle, String travellerName,
                            LocalDate startsOn, LocalDate endsOn, BigDecimal amount) implements TripEvent {
}
