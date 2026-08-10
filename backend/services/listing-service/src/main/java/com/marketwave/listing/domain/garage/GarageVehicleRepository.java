package com.marketwave.listing.domain.garage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GarageVehicleRepository extends JpaRepository<GarageVehicle, UUID> {

    List<GarageVehicle> findByOwnerIdOrderByCreatedAt(UUID ownerId);

    long countByOwnerId(UUID ownerId);
}
