package com.marketwave.listing.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.core.text.Slugs;
import com.marketwave.commons.jpa.BaseEntity;
import com.marketwave.listing.domain.moderation.ModerationReport;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The ad aggregate: vehicle details, offer, photos and lifecycle. Every status change goes
 * through {@link #moveTo}, which enforces {@link AdStatus}'s transition table.
 */
@Entity
@Table(name = "vehicle_ads")
public class VehicleAd extends BaseEntity {

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "store_id")
    private UUID storeId;

    /** Fixed at creation so shared links keep working when the title changes. */
    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AdStatus status;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "category_id", nullable = false)
    private int categoryId;

    @Column(name = "brand_id", nullable = false)
    private int brandId;

    @Column(name = "model_id", nullable = false)
    private int modelId;

    @Column(name = "body_type_id")
    private Integer bodyTypeId;

    @Column(name = "manufacture_year", nullable = false)
    private int manufactureYear;

    @Column(name = "registration_year")
    private Integer registrationYear;

    @Column(name = "mileage_km")
    private Integer mileageKm;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type")
    private FuelType fuelType;

    @Enumerated(EnumType.STRING)
    @Column(name = "transmission")
    private Transmission transmission;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_condition", nullable = false)
    private VehicleCondition condition;

    @Column(name = "engine_cc")
    private Integer engineCc;

    @Column(name = "color")
    private String color;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "features", nullable = false)
    private List<String> features = new ArrayList<>();

    @Column(name = "price", nullable = false)
    private BigDecimal price;

    @Column(name = "currency", nullable = false)
    private String currency;

    @Column(name = "negotiable", nullable = false)
    private boolean negotiable;

    @Column(name = "country", nullable = false)
    private String country;

    @Column(name = "city", nullable = false)
    private String city;

    @Column(name = "latitude")
    private BigDecimal latitude;

    @Column(name = "longitude")
    private BigDecimal longitude;

    @Column(name = "contact_phone")
    private String contactPhone;

    @Column(name = "show_phone", nullable = false)
    private boolean showPhone;

    /** In stock, or a dealer's pre-order (on its way); see {@link Availability}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "availability", nullable = false)
    private Availability.Type availability = Availability.Type.IN_STOCK;

    /** The first day of the month a pre-order should arrive. */
    @Column(name = "expected_arrival")
    private LocalDate expectedArrival;

    @Column(name = "origin_country")
    private String originCountry;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "moderation_flags", nullable = false)
    private List<String> moderationFlags = new ArrayList<>();

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "paused_by_system", nullable = false)
    private boolean pausedBySystem;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "sold_at")
    private Instant soldAt;

    /** Written only by atomic counter updates, never by saving the entity (no lost updates). */
    @Column(name = "like_count", insertable = false, updatable = false)
    private int likeCount;

    @Column(name = "view_count", insertable = false, updatable = false)
    private int viewCount;

    @OneToMany(mappedBy = "ad", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<AdMedia> media = new ArrayList<>();

    protected VehicleAd() {
    }

    private VehicleAd(UUID id, UUID ownerId, UUID storeId, AdContent content) {
        super(id);
        this.ownerId = ownerId;
        this.storeId = storeId;
        this.slug = Slugs.slugifyUnique(content.title(), id);
        this.status = AdStatus.DRAFT;
        apply(content);
    }

    public static VehicleAd draft(UUID ownerId, UUID storeId, AdContent content) {
        return new VehicleAd(UuidV7.generate(), ownerId, storeId, content);
    }

    // ── Content ─────────────────────────────────────────────────────────────────────────

    public void update(AdContent content) {
        if (!status.isEditable()) {
            throw new BusinessRuleException("AD_NOT_EDITABLE", "A " + status.name().toLowerCase() + " ad cannot be edited");
        }
        apply(content);
    }

    private void apply(AdContent content) {
        this.title = content.title().trim();
        this.description = content.description() == null ? null : content.description().trim();
        this.categoryId = content.categoryId();
        this.brandId = content.brandId();
        this.modelId = content.modelId();
        this.bodyTypeId = content.bodyTypeId();
        this.manufactureYear = content.manufactureYear();
        this.registrationYear = content.registrationYear();
        this.mileageKm = content.mileageKm();
        this.fuelType = content.fuelType();
        this.transmission = content.transmission();
        this.condition = content.condition();
        this.engineCc = content.engineCc();
        this.color = content.color();
        this.features = new ArrayList<>(content.features().stream().map(VehicleFeature::key).distinct().toList());
        this.price = content.price();
        this.currency = content.currency().toUpperCase();
        this.negotiable = content.negotiable();
        this.country = content.country().toUpperCase();
        this.city = content.city().trim();
        this.latitude = content.latitude();
        this.longitude = content.longitude();
        this.contactPhone = content.contactPhone();
        this.showPhone = content.showPhone();
        Availability offer = content.availability();
        if (offer.preOrder() && storeId == null) {
            throw new BusinessRuleException("PREORDER_NEEDS_STORE", "Only dealers can list vehicles on pre-order: post it from your store");
        }
        this.availability = offer.type();
        this.expectedArrival = offer.expectedArrival() == null ? null : offer.expectedArrival().atDay(1);
        this.originCountry = offer.originCountry();
    }

    // ── Lifecycle ───────────────────────────────────────────────────────────────────────

    /**
     * Seller submits the ad. Automatic moderation already ran: a blocking finding rejects it
     * straight away (no slot is used); otherwise it waits for a slot.
     */
    public void submit(ModerationReport report, Instant now) {
        if (readyPhotoCount() == 0) {
            throw new BusinessRuleException("PHOTOS_REQUIRED", "Add at least one photo before submitting");
        }
        if (report.blocked()) {
            moveTo(AdStatus.REJECTED);
            rejectionReason = report.summary();
        } else {
            moveTo(AdStatus.SUBMITTED);
            rejectionReason = null;
            submittedAt = now;
        }
        moderationFlags = new ArrayList<>(report.findingCodes());
    }

    /** A slot was reserved: publish directly if moderation found nothing and the seller is trusted. */
    public void slotGranted(boolean autoApprove, Instant now, Duration lifetime) {
        if (autoApprove) {
            moveTo(AdStatus.ACTIVE);
            activate(now, lifetime);
        } else {
            moveTo(AdStatus.PENDING_REVIEW);
        }
    }

    public void slotDenied() {
        moveTo(AdStatus.PAYMENT_REQUIRED);
    }

    /** A paid slot arrived for an ad that was waiting for one: it is submitted again, as is. */
    public void slotPaidFor(Instant now) {
        moveTo(AdStatus.SUBMITTED);
        submittedAt = now;
    }

    public void approve(Instant now, Duration lifetime) {
        moveTo(AdStatus.ACTIVE);
        activate(now, lifetime);
        moderationFlags = new ArrayList<>();
    }

    public void reject(String reason) {
        moveTo(AdStatus.REJECTED);
        rejectionReason = reason;
    }

    /** A live ad was edited in a way automatic moderation wants a human to look at. */
    public void sendBackToReview(ModerationReport report) {
        moveTo(AdStatus.PENDING_REVIEW);
        moderationFlags = new ArrayList<>(report.findingCodes());
    }

    /** Back to draft so the seller can keep editing (withdraws a pending submission). */
    public void withdraw() {
        moveTo(AdStatus.DRAFT);
    }

    public void pause(boolean bySystem) {
        moveTo(AdStatus.PAUSED);
        pausedBySystem = bySystem;
    }

    public void reactivate(Instant now) {
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            throw new BusinessRuleException("AD_EXPIRED", "This ad has expired. Renew it to publish it again.");
        }
        moveTo(AdStatus.ACTIVE);
        pausedBySystem = false;
    }

    public void markSold(Instant now) {
        moveTo(AdStatus.SOLD);
        soldAt = now;
    }

    public void expire() {
        moveTo(AdStatus.EXPIRED);
    }

    public void renew(Instant now) {
        moveTo(AdStatus.SUBMITTED);
        submittedAt = now;
    }

    public void remove(String reason) {
        moveTo(AdStatus.REMOVED);
        rejectionReason = reason;
    }

    private void activate(Instant now, Duration lifetime) {
        if (publishedAt == null) {
            publishedAt = now;
        }
        expiresAt = now.plus(lifetime);
        rejectionReason = null;
    }

    private void moveTo(AdStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new BusinessRuleException("INVALID_STATUS_TRANSITION",
                    "Cannot change an ad from " + status + " to " + next,
                    Map.of("from", status.name(), "to", next.name()));
        }
        status = next;
    }

    // ── Media ───────────────────────────────────────────────────────────────────────────

    public AdMedia addMedia(MediaView view, String contentType, long sizeBytes, int maxPhotos) {
        if (!status.isEditable()) {
            throw new BusinessRuleException("AD_NOT_EDITABLE", "Photos cannot be changed on a " + status.name().toLowerCase() + " ad");
        }
        if (media.size() >= maxPhotos) {
            throw new BusinessRuleException("TOO_MANY_PHOTOS", "An ad can have at most " + maxPhotos + " photos");
        }
        AdMedia item = AdMedia.pending(this, view, contentType, sizeBytes, media.size());
        media.add(item);
        return item;
    }

    public AdMedia media(UUID mediaId) {
        return media.stream().filter(item -> item.getId().equals(mediaId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Photo", mediaId));
    }

    public AdMedia removeMedia(UUID mediaId) {
        AdMedia item = media(mediaId);
        media.remove(item);
        renumberMedia();
        return item;
    }

    /** New order of all photos; the first one becomes the cover photo. */
    public void reorderMedia(List<UUID> orderedIds) {
        Map<UUID, AdMedia> byId = media.stream().collect(Collectors.toMap(AdMedia::getId, Function.identity()));
        if (orderedIds.size() != byId.size() || !byId.keySet().containsAll(orderedIds)) {
            throw new BusinessRuleException("INVALID_PHOTO_ORDER", "The new order must list every photo exactly once");
        }
        for (int i = 0; i < orderedIds.size(); i++) {
            byId.get(orderedIds.get(i)).moveTo(i);
        }
        media.sort(Comparator.comparingInt(AdMedia::getSortOrder));
    }

    private void renumberMedia() {
        for (int i = 0; i < media.size(); i++) {
            media.get(i).moveTo(i);
        }
    }

    public long readyPhotoCount() {
        return media.stream().filter(AdMedia::isReady).count();
    }

    public Optional<AdMedia> coverPhoto() {
        return media.stream().filter(AdMedia::isReady).findFirst();
    }

    public boolean isOwnedBy(UUID userId) {
        return ownerId.equals(userId);
    }

    // ── Read access ─────────────────────────────────────────────────────────────────────

    public UUID getOwnerId() { return ownerId; }
    public UUID getStoreId() { return storeId; }
    public String getSlug() { return slug; }
    public AdStatus getStatus() { return status; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getCategoryId() { return categoryId; }
    public int getBrandId() { return brandId; }
    public int getModelId() { return modelId; }
    public Integer getBodyTypeId() { return bodyTypeId; }
    public int getManufactureYear() { return manufactureYear; }
    public Integer getRegistrationYear() { return registrationYear; }
    public Integer getMileageKm() { return mileageKm; }
    public FuelType getFuelType() { return fuelType; }
    public Transmission getTransmission() { return transmission; }
    public VehicleCondition getCondition() { return condition; }
    public Integer getEngineCc() { return engineCc; }
    public String getColor() { return color; }
    public List<String> getFeatures() { return Collections.unmodifiableList(features); }
    public BigDecimal getPrice() { return price; }
    public String getCurrency() { return currency; }
    public boolean isNegotiable() { return negotiable; }
    public String getCountry() { return country; }
    public String getCity() { return city; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getContactPhone() { return contactPhone; }
    public boolean isShowPhone() { return showPhone; }
    public Availability getAvailability() {
        return new Availability(availability, expectedArrival == null ? null : YearMonth.from(expectedArrival), originCountry);
    }
    public List<String> getModerationFlags() { return Collections.unmodifiableList(moderationFlags); }
    public String getRejectionReason() { return rejectionReason; }
    public boolean isPausedBySystem() { return pausedBySystem; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getSoldAt() { return soldAt; }
    public int getLikeCount() { return likeCount; }
    public int getViewCount() { return viewCount; }
    public List<AdMedia> getMedia() { return Collections.unmodifiableList(media); }
}
