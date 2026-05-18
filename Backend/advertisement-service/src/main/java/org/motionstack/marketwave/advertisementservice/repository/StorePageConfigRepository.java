package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.StorePageConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface StorePageConfigRepository extends JpaRepository<StorePageConfig, UUID> {
    Optional<StorePageConfig> findByStoreId(UUID storeId);
}
