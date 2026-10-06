package com.marketwave.search.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A search a user wants to come back to, and be alerted about. The criteria live in plain
 * columns (not a JSON blob) so new ads can be matched against all saved searches with one
 * indexed SQL query; the original query string is kept to run the search again as saved.
 */
@Entity
@Table(name = "saved_searches")
public class SavedSearch extends BaseEntity {

    public static final int MAX_NAME_LENGTH = 100;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "query_string", nullable = false)
    private String queryString;

    @Column(name = "q")
    private String text;

    @Column(name = "category_slug")
    private String category;

    @Column(name = "brand_slug")
    private String brand;

    @Column(name = "model_slug")
    private String model;

    @Column(name = "body_type_slug")
    private String bodyType;

    @Column(name = "fuel_type")
    private String fuelType;

    @Column(name = "transmission")
    private String transmission;

    @Column(name = "condition")
    private String condition;

    @Column(name = "availability")
    private String availability;

    @Column(name = "year_min")
    private Integer yearMin;

    @Column(name = "year_max")
    private Integer yearMax;

    @Column(name = "price_min")
    private BigDecimal priceMin;

    @Column(name = "price_max")
    private BigDecimal priceMax;

    @Column(name = "mileage_max")
    private Integer mileageMax;

    @Column(name = "country")
    private String country;

    @Column(name = "city")
    private String city;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "radius_km")
    private Integer radiusKm;

    @Column(name = "alerts_enabled", nullable = false)
    private boolean alertsEnabled;

    @Column(name = "match_count", nullable = false, insertable = false, updatable = false)
    private int matchCount;

    @Column(name = "last_matched_at", insertable = false, updatable = false)
    private Instant lastMatchedAt;

    protected SavedSearch() {
    }

    public SavedSearch(UUID userId, String name, String queryString, SearchCriteria criteria, boolean alertsEnabled) {
        super(UuidV7.generate());
        this.userId = userId;
        rename(name);
        replaceCriteria(queryString, criteria);
        this.alertsEnabled = alertsEnabled;
    }

    public void rename(String newName) {
        String trimmed = newName == null ? "" : newName.strip();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException("INVALID_NAME", "Give the search a name of 1-" + MAX_NAME_LENGTH + " characters");
        }
        this.name = trimmed;
    }

    public void replaceCriteria(String newQueryString, SearchCriteria criteria) {
        this.queryString = newQueryString;
        this.text = criteria.text();
        this.category = criteria.category();
        this.brand = criteria.brand();
        this.model = criteria.model();
        this.bodyType = criteria.bodyType();
        this.fuelType = criteria.fuelType();
        this.transmission = criteria.transmission();
        this.condition = criteria.condition();
        this.availability = criteria.availability();
        this.yearMin = criteria.yearMin();
        this.yearMax = criteria.yearMax();
        this.priceMin = criteria.priceMin();
        this.priceMax = criteria.priceMax();
        this.mileageMax = criteria.mileageMax();
        this.country = criteria.country();
        this.city = criteria.city();
        this.latitude = criteria.near() == null ? null : criteria.near().latitude();
        this.longitude = criteria.near() == null ? null : criteria.near().longitude();
        this.radiusKm = criteria.radiusKm();
    }

    public void setAlertsEnabled(boolean enabled) {
        this.alertsEnabled = enabled;
    }

    public boolean isOwnedBy(UUID user) {
        return userId.equals(user);
    }

    public SearchCriteria criteria() {
        return SearchCriteria.builder()
                .text(text).country(country).category(category).brand(brand).model(model).bodyType(bodyType)
                .fuelType(fuelType).transmission(transmission).condition(condition).availability(availability)
                .yearMin(yearMin).yearMax(yearMax).priceMin(priceMin).priceMax(priceMax).mileageMax(mileageMax)
                .city(city).near(latitude == null ? null : new GeoPoint(latitude, longitude), radiusKm)
                .build();
    }

    public UUID getUserId() { return userId; }
    public String getName() { return name; }
    public String getQueryString() { return queryString; }
    public boolean isAlertsEnabled() { return alertsEnabled; }
    public int getMatchCount() { return matchCount; }
    public Instant getLastMatchedAt() { return lastMatchedAt; }
}
