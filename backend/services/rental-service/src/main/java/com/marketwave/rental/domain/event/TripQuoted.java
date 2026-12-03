package com.marketwave.rental.domain.event;

import java.math.BigDecimal;
import java.util.UUID;

/** The operator quoted a price for the trip. */
public record TripQuoted(UUID busId, UUID requestId, UUID travellerId, UUID tripId, String busName, String tripTitle,
                         BigDecimal amount, String message) implements TripEvent {
}
