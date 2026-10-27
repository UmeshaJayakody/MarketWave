package com.marketwave.search.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * A buyer's "wanted" notice: what they are looking for, in the same criteria a search has
 * (in columns, so a new ad is matched against every open request in one query), plus words
 * for sellers to read. Open for {@link #OPEN_FOR}, or until the buyer closes it.
 */
@Entity
@Table(name = "wanted_requests")
public class WantedRequest extends BaseEntity {

    public static final Duration OPEN_FOR = Duration.ofDays(60);
    public static final int MAX_TITLE_LENGTH = 120;
    public static final int MAX_DESCRIPTION_LENGTH = 1000;

    public enum Status { OPEN, CLOSED }

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "buyer_name", nullable = false, updatable = false)
    private String buyerName;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "query_string", nullable = false)
    private String queryString;

    @Column(name = "country", nullable = false)
    private String country;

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

    @Column(name = "place_name")
    private String placeName;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "radius_km")
    private Integer radiusKm;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "match_count", nullable = false, insertable = false, updatable = false)
    private int matchCount;

    @Column(name = "last_matched_at", insertable = false, updatable = false)
    private Instant lastMatchedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    protected WantedRequest() {
    }

    /**
     * @param criteria  what fits; its keywords are not used for matching (the description says
     *                  it in words), and some filter besides the country is required
     * @param placeName where the buyer is looking, for people to read ("Kandy"), or null
     */
    public WantedRequest(UUID userId, String buyerName, String title, String description, String queryString,
                         SearchCriteria criteria, String placeName, Instant now) {
        super(UuidV7.generate());
        String cleanTitle = title == null ? "" : title.strip();
        if (cleanTitle.isEmpty() || cleanTitle.length() > MAX_TITLE_LENGTH) {
            throw new BadRequestException("INVALID_TITLE", "Give the request a title of 1-" + MAX_TITLE_LENGTH + " characters");
        }
        String cleanDescription = description == null || description.isBlank() ? null : description.strip();
        if (cleanDescription != null && cleanDescription.length() > MAX_DESCRIPTION_LENGTH) {
            throw new BadRequestException("INVALID_DESCRIPTION", "Keep the description under " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        SearchCriteria filtersOnly = criteria.toBuilder().text(null).storeId(null).build();
        if (filtersOnly.equals(SearchCriteria.builder().country(criteria.country()).build())) {
            throw new BusinessRuleException("WANTED_REQUEST_EMPTY",
                    "Say something about the vehicle: a make, a type, a budget or a year");
        }
        this.userId = userId;
        this.buyerName = buyerName;
        this.title = cleanTitle;
        this.description = cleanDescription;
        this.queryString = queryString;
        this.country = criteria.country();
        this.category = criteria.category();
        this.brand = criteria.brand();
        this.model = criteria.model();
        this.bodyType = criteria.bodyType();
        this.fuelType = criteria.fuelType();
        this.transmission = criteria.transmission();
        this.condition = criteria.condition();
        this.yearMin = criteria.yearMin();
        this.yearMax = criteria.yearMax();
        this.priceMin = criteria.priceMin();
        this.priceMax = criteria.priceMax();
        this.mileageMax = criteria.mileageMax();
        this.placeName = placeName;
        this.latitude = criteria.near() == null ? null : criteria.near().latitude();
        this.longitude = criteria.near() == null ? null : criteria.near().longitude();
        this.radiusKm = criteria.radiusKm();
        this.status = Status.OPEN;
        this.expiresAt = now.plus(OPEN_FOR);
    }

    public boolean isOpen(Instant now) {
        return status == Status.OPEN && expiresAt.isAfter(now);
    }

    public void close(Instant now) {
        if (status == Status.OPEN) {
            status = Status.CLOSED;
            closedAt = now;
        }
    }

    public boolean isOwnedBy(UUID user) {
        return userId.equals(user);
    }

    public UUID getUserId() { return userId; }
    public String getBuyerName() { return buyerName; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getQueryString() { return queryString; }
    public String getCountry() { return country; }
    public String getCategory() { return category; }
    public BigDecimal getPriceMax() { return priceMax; }
    public String getPlaceName() { return placeName; }
    public Integer getRadiusKm() { return radiusKm; }
    public Status getStatus() { return status; }
    public int getMatchCount() { return matchCount; }
    public Instant getLastMatchedAt() { return lastMatchedAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
