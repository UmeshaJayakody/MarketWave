package com.marketwave.rental.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RentalVehicleRepository extends JpaRepository<RentalVehicle, UUID> {

    Optional<RentalVehicle> findBySlug(String slug);

    List<RentalVehicle> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    List<RentalVehicle> findByHostIdAndStatusOrderByApprovedAtDesc(UUID hostId, VehicleStatus status);

    List<RentalVehicle> findByStatusOrderBySubmittedAtAsc(VehicleStatus status, Limit limit);

    /**
     * Locks the vehicle's row until the transaction ends. Accepting a booking takes it first, so
     * two accepts for overlapping days run one after the other and the second sees the first.
     */
    @Query(value = "select id from rental_vehicles where id = :id for update", nativeQuery = true)
    Optional<UUID> lockById(UUID id);
}
