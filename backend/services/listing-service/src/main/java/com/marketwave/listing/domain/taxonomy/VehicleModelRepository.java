package com.marketwave.listing.domain.taxonomy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VehicleModelRepository extends JpaRepository<VehicleModel, Integer> {

    List<VehicleModel> findByBrandIdOrderByName(Integer brandId);
}
