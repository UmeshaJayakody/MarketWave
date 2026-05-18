package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.PreorderMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PreorderMessageRepository extends JpaRepository<PreorderMessage, UUID> {
    List<PreorderMessage> findByPreorderIdOrderByCreatedAtAsc(UUID preorderId);
}
