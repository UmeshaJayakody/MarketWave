package com.marketwave.station.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    /** Average and count of the shown reviews. */
    record Summary(Double average, Long count) {
    }

    Optional<Review> findByStationIdAndAuthorId(UUID stationId, UUID authorId);

    Page<Review> findByStationIdAndHiddenFalseOrderByCreatedAtDesc(UUID stationId, Pageable page);

    @Query("select new com.marketwave.station.domain.ReviewRepository$Summary(coalesce(avg(r.rating), 0.0), count(r)) "
            + "from Review r where r.stationId = :stationId and r.hidden = false")
    Summary summarize(UUID stationId);

    /** How many reviews give each number of stars: [stars, count] rows. */
    @Query("select r.rating, count(r) from Review r where r.stationId = :stationId and r.hidden = false group by r.rating")
    List<Object[]> countByStars(UUID stationId);
}
