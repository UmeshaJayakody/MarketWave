package org.motionstack.marketwave.advertisementservice.repository;

import org.motionstack.marketwave.advertisementservice.model.Store;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface StoreRepository extends JpaRepository<Store, UUID> {
    boolean existsByName(String name);
    boolean existsBySlug(String slug);
    Optional<Store> findBySlug(String slug);
    Optional<Store> findByOwnerId(UUID ownerId);

    @Query("SELECT s FROM Store s WHERE :q = '' OR LOWER(s.name) LIKE LOWER(CONCAT('%', :q, '%'))")
    Page<Store> search(@Param("q") String q, Pageable pageable);
}
