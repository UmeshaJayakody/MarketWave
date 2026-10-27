package com.marketwave.station.domain.event;

import java.time.Instant;
import java.util.UUID;

/** The owner accepted a booking: the customer is expected then. */
public record BookingAccepted(UUID stationId, UUID bookingId, UUID customerId, String stationName, String stationSlug, String serviceName, Instant startsAt, String message) implements StationEvent {
}
