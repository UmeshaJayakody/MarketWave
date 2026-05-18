package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.Preorder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PreorderRepository extends JpaRepository<Preorder, UUID> {
    List<Preorder> findByAdId(UUID adId);
    List<Preorder> findByCustomerId(UUID customerId);
    List<Preorder> findByAdIdIn(List<UUID> adIds);
}
