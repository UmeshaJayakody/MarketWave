package com.marketwave.rental.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RentalReviewRepository extends JpaRepository<RentalReview, UUID> {

    /** Average and count of the shown reviews. */
    record Summary(Double average, Long count) {
    }

    Optional<RentalReview> findByBookingId(UUID bookingId);

    Page<RentalReview> findByVehicleIdAndHiddenFalseOrderByCreatedAtDesc(UUID vehicleId, Pageable page);

    Page<RentalReview> findByHostIdAndHiddenFalseOrderByCreatedAtDesc(UUID hostId, Pageable page);

    @Query("select new com.marketwave.rental.domain.RentalReviewRepository$Summary(coalesce(avg(r.rating), 0.0), count(r)) "
            + "from RentalReview r where r.vehicleId = :vehicleId and r.hidden = false")
    Summary summarizeVehicle(UUID vehicleId);

    @Query("select new com.marketwave.rental.domain.RentalReviewRepository$Summary(coalesce(avg(r.rating), 0.0), count(r)) "
            + "from RentalReview r where r.hostId = :hostId and r.hidden = false")
    Summary summarizeHost(UUID hostId);

    /** How many reviews give each number of stars: [stars, count] rows. */
    @Query("select r.rating, count(r) from RentalReview r where r.vehicleId = :vehicleId and r.hidden = false group by r.rating")
    List<Object[]> countByStars(UUID vehicleId);
}
