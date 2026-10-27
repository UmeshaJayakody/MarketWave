package com.marketwave.rental.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RentalBookingRepository extends JpaRepository<RentalBooking, UUID> {

    Optional<RentalBooking> findByRenterIdAndIdempotencyKey(UUID renterId, String idempotencyKey);

    /** Bookings in these states touching the days from {@code from} to {@code to}, both included. */
    @Query("select b from RentalBooking b where b.vehicleId = :vehicleId and b.status in :statuses "
            + "and b.startsOn <= :to and b.endsOn >= :from order by b.startsOn")
    List<RentalBooking> findOverlapping(UUID vehicleId, Collection<RentalBooking.Status> statuses, LocalDate from, LocalDate to);

    List<RentalBooking> findByRenterIdOrderByStartsOnDesc(UUID renterId, Limit limit);

    /** The owner's bookings in these states, ending on or after a day, soonest first. */
    @Query("select b from RentalBooking b where b.ownerId = :ownerId and b.status in :statuses and b.endsOn >= :from "
            + "and (:vehicleId is null or b.vehicleId = :vehicleId) order by b.startsOn, b.createdAt")
    List<RentalBooking> findForOwner(UUID ownerId, UUID vehicleId, Collection<RentalBooking.Status> statuses, LocalDate from,
                                     Limit limit);

    /** Requests waiting for the owner, per vehicle: [vehicleId, count] rows. */
    @Query("select b.vehicleId, count(b) from RentalBooking b where b.ownerId = :ownerId and b.status = 'REQUESTED' group by b.vehicleId")
    List<Object[]> countWaitingByVehicle(UUID ownerId);

    boolean existsByVehicleIdAndRenterIdAndStatusInAndStartsOnLessThanEqualAndEndsOnGreaterThanEqual(
            UUID vehicleId, UUID renterId, Collection<RentalBooking.Status> statuses, LocalDate to, LocalDate from);
}
