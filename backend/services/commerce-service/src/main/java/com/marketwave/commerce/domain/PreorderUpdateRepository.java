package com.marketwave.commerce.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PreorderUpdateRepository extends JpaRepository<PreorderUpdate, UUID> {

    List<PreorderUpdate> findByPreorderIdOrderByAtAsc(UUID preorderId);
}
