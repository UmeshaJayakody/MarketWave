package com.marketwave.station.domain.event;

import java.util.UUID;

/** An admin approved a new station: it is on the map now. */
public record StationApproved(UUID stationId, UUID ownerId, String name, String slug) implements StationEvent {
}
