package com.marketwave.rental.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripBusRepository extends JpaRepository<TripBus, UUID> {

    Optional<TripBus> findBySlug(String slug);

    List<TripBus> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    List<TripBus> findByHostIdAndStatusOrderByApprovedAtDesc(UUID hostId, VehicleStatus status);

    List<TripBus> findByStatusOrderBySubmittedAtAsc(VehicleStatus status, Limit limit);

    boolean existsByDriverIdOrConductorId(UUID driverId, UUID conductorId);

    /** Locks the bus's row until the transaction ends: confirmations for it run one after another. */
    @Query(value = "select id from trip_buses where id = :id for update", nativeQuery = true)
    Optional<UUID> lockById(UUID id);
}
