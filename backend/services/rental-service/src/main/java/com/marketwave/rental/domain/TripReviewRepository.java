package com.marketwave.rental.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface TripReviewRepository extends JpaRepository<TripReview, UUID> {

    Optional<TripReview> findByRequestId(UUID requestId);

    Page<TripReview> findByBusIdAndHiddenFalseOrderByCreatedAtDesc(UUID busId, Pageable page);

    Page<TripReview> findByHostIdAndHiddenFalseOrderByCreatedAtDesc(UUID hostId, Pageable page);

    @Query("select new com.marketwave.rental.domain.RentalReviewRepository$Summary(coalesce(avg(r.rating), 0.0), count(r)) "
            + "from TripReview r where r.busId = :busId and r.hidden = false")
    RentalReviewRepository.Summary summarizeBus(UUID busId);

    @Query("select new com.marketwave.rental.domain.RentalReviewRepository$Summary(coalesce(avg(r.rating), 0.0), count(r)) "
            + "from TripReview r where r.hostId = :hostId and r.hidden = false")
    RentalReviewRepository.Summary summarizeHost(UUID hostId);
}
