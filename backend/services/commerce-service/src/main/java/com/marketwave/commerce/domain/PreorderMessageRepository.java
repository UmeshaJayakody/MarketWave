package com.marketwave.commerce.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PreorderMessageRepository extends JpaRepository<PreorderMessage, UUID> {

    List<PreorderMessage> findByPreorderIdOrderBySentAt(UUID preorderId);
}
