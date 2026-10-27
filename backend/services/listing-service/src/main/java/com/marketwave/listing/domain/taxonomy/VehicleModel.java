package com.marketwave.listing.domain.taxonomy;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;
import org.hibernate.annotations.Immutable;

/** A model belongs to one brand and one category (Honda Dio is a motorcycle, Honda Fit a car). */
@Entity
@Table(name = "vehicle_models")
@Immutable
@Cacheable
@Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
public class VehicleModel {

    @Id
    private Integer id;

    @Column(name = "brand_id", nullable = false)
    private Integer brandId;

    @Column(name = "category_id", nullable = false)
    private Integer categoryId;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String name;

    protected VehicleModel() {
    }

    public Integer getId() {
        return id;
    }

    public Integer getBrandId() {
        return brandId;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }
}
