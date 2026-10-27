package com.marketwave.station.domain.event;

import java.time.Instant;
import java.util.UUID;

/** A customer asked for a time; the owner answers it. */
public record BookingRequested(UUID stationId, UUID bookingId, UUID ownerId, String stationName, String customerName, String serviceName, Instant startsAt) implements StationEvent {
}
