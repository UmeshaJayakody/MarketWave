package com.marketwave.search.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface WantedRequestRepository extends JpaRepository<WantedRequest, UUID> {

    List<WantedRequest> findByUserIdOrderByCreatedAtDesc(UUID userId);

    long countByUserIdAndStatusAndExpiresAtAfter(UUID userId, WantedRequest.Status status, Instant now);

    /** The public board: open requests in a country, newest first. */
    List<WantedRequest> findByStatusAndCountryAndExpiresAtAfterOrderByCreatedAtDesc(
            WantedRequest.Status status, String country, Instant now, Limit limit);

    List<WantedRequest> findByStatusAndCountryAndCategoryAndExpiresAtAfterOrderByCreatedAtDesc(
            WantedRequest.Status status, String country, String category, Instant now, Limit limit);
}
