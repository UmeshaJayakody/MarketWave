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

    /** The trip planner in numbers: buses taking trips, their operators, seats and home towns. */
    interface Stats {
        long getBuses();
        long getOperators();
        long getSeats();
        long getTowns();
    }

    @Query(value = "select count(*) as buses, count(distinct host_id) as operators, coalesce(sum(seats), 0) as seats, "
            + "count(distinct lower(city)) as towns from trip_buses where status = 'APPROVED'", nativeQuery = true)
    Stats stats();

    /** Locks the bus's row until the transaction ends: confirmations for it run one after another. */
    @Query(value = "select id from trip_buses where id = :id for update", nativeQuery = true)
    Optional<UUID> lockById(UUID id);
}
