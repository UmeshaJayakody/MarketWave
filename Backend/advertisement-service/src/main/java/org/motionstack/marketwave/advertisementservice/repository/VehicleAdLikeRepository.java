package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.VehicleAdLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VehicleAdLikeRepository extends JpaRepository<VehicleAdLike, UUID> {
    boolean existsByUserIdAndAdId(UUID userId, UUID adId);
    Optional<VehicleAdLike> findByUserIdAndAdId(UUID userId, UUID adId);
    long countByAdId(UUID adId);
    List<VehicleAdLike> findByUserId(UUID userId);
}
