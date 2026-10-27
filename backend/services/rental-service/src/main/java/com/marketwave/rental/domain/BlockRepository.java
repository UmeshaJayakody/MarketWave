package com.marketwave.rental.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BlockRepository extends JpaRepository<Block, UUID> {

    /** Blocks touching the days from {@code from} to {@code to}, both included. */
    @Query("select b from Block b where b.vehicleId = :vehicleId and b.startsOn <= :to and b.endsOn >= :from order by b.startsOn")
    List<Block> findOverlapping(UUID vehicleId, LocalDate from, LocalDate to);

    List<Block> findByVehicleIdAndEndsOnGreaterThanEqualOrderByStartsOn(UUID vehicleId, LocalDate from);

    Optional<Block> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
