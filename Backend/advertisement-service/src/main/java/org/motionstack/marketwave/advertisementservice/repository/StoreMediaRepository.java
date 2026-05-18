package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.StoreMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface StoreMediaRepository extends JpaRepository<StoreMedia, UUID> {
    List<StoreMedia> findByStoreIdOrderBySortOrderAsc(UUID storeId);
    void deleteByStoreId(UUID storeId);
}
