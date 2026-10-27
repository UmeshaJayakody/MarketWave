package com.marketwave.station.domain.event;

import java.util.UUID;

/** Someone reviewed a station (or changed their review). */
public record ReviewPosted(UUID stationId, UUID reviewId, UUID ownerId, String stationName, String authorName, int rating, String comment) implements StationEvent {
}
