package com.marketwave.listing.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AdMediaRepository extends JpaRepository<AdMedia, UUID> {

    /** Photos stuck in processing (e.g. the instance died mid-way), for the retry sweeper. */
    List<AdMedia> findByStatusAndUpdatedAtBefore(MediaStatus status, Instant before);
}
