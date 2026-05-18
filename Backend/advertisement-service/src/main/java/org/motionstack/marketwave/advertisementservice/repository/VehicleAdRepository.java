package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.VehicleAd;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface VehicleAdRepository extends JpaRepository<VehicleAd, UUID> {

    Page<VehicleAd> findByStatus(String status, Pageable pageable);

    Page<VehicleAd> findByOwnerId(UUID ownerId, Pageable pageable);

    Page<VehicleAd> findByStoreId(UUID storeId, Pageable pageable);

    @Query("""
        SELECT a FROM VehicleAd a
        WHERE (:status IS NULL OR a.status = :status)
          AND (:country IS NULL OR a.country = :country)
          AND (:categoryId IS NULL OR a.categoryId = :categoryId)
          AND (:brandId IS NULL OR a.brandId = :brandId)
          AND (:modelId IS NULL OR a.modelId = :modelId)
          AND (:condition IS NULL OR a.condition = :condition)
          AND (:fuelType IS NULL OR a.fuelType = :fuelType)
          AND (:transmission IS NULL OR a.transmission = :transmission)
          AND (:yearMin IS NULL OR a.year >= :yearMin)
          AND (:yearMax IS NULL OR a.year <= :yearMax)
          AND (:priceMin IS NULL OR a.price >= :priceMin)
          AND (:priceMax IS NULL OR a.price <= :priceMax)
          AND (:q = '' OR LOWER(a.title) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(a.description) LIKE LOWER(CONCAT('%', :q, '%')))
        """)
    Page<VehicleAd> search(
            @Param("status") String status,
            @Param("country") String country,
            @Param("categoryId") Long categoryId,
            @Param("brandId") Long brandId,
            @Param("modelId") Long modelId,
            @Param("condition") String condition,
            @Param("fuelType") String fuelType,
            @Param("transmission") String transmission,
            @Param("yearMin") Integer yearMin,
            @Param("yearMax") Integer yearMax,
            @Param("priceMin") java.math.BigDecimal priceMin,
            @Param("priceMax") java.math.BigDecimal priceMax,
            @Param("q") String q,
            Pageable pageable);

    List<VehicleAd> findTop12ByStatusOrderByCreatedAtDesc(String status);
}
