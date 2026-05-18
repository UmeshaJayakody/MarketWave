package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.VehicleMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface VehicleMediaRepository extends JpaRepository<VehicleMedia, UUID> {
    List<VehicleMedia> findByAdIdOrderBySortOrderAsc(UUID adId);
    void deleteByAdId(UUID adId);
}
