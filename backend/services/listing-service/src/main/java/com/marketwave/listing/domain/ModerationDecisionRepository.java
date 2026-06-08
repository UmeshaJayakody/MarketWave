package com.marketwave.listing.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ModerationDecisionRepository extends JpaRepository<ModerationDecision, UUID> {

    List<ModerationDecision> findByAdIdOrderByCreatedAtDesc(UUID adId);
}
