package com.marketwave.listing.domain.taxonomy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<VehicleCategory, Integer> {

    List<VehicleCategory> findAllByOrderBySortOrder();
}
