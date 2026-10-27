package com.marketwave.listing.domain.taxonomy;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;
import org.hibernate.annotations.Immutable;

@Entity
@Table(name = "brands")
@Immutable
@Cacheable
@Cache(usage = CacheConcurrencyStrategy.READ_ONLY)
public class Brand {

    @Id
    private Integer id;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String name;

    /** Shown first in pickers. */
    @Column(nullable = false)
    private boolean popular;

    protected Brand() {
    }

    public Integer getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public boolean isPopular() {
        return popular;
    }
}
