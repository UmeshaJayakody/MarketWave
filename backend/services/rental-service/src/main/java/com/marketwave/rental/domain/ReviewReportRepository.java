package com.marketwave.rental.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, UUID> {

    boolean existsByReviewIdAndReporterId(UUID reviewId, UUID reporterId);

    List<ReviewReport> findBySubjectAndStatusOrderByCreatedAtAsc(ReviewReport.Subject subject, ReviewReport.Status status,
                                                                 Limit limit);

    List<ReviewReport> findByReviewIdAndStatus(UUID reviewId, ReviewReport.Status status);
}
