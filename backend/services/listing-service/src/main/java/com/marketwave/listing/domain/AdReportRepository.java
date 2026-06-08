package com.marketwave.listing.domain;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AdReportRepository extends JpaRepository<AdReport, UUID> {

    boolean existsByAdIdAndReporterId(UUID adId, UUID reporterId);

    List<AdReport> findByStatusOrderByCreatedAt(AdReport.Status status, Pageable page);

    long countByAdIdAndStatus(UUID adId, AdReport.Status status);
}
