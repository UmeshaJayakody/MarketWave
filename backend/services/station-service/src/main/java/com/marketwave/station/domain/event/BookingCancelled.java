package com.marketwave.station.domain.event;

import java.time.Instant;
import java.util.UUID;

/** The customer called a booking off. */
public record BookingCancelled(UUID stationId, UUID bookingId, UUID ownerId, String stationName, String customerName, Instant startsAt) implements StationEvent {
}
