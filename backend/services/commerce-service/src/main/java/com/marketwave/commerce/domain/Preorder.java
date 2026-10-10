package com.marketwave.commerce.domain;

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
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * A buyer's registration for a dealer's pre-order vehicle: who they are, which stage the dealer
 * has moved them to, any deposit the dealer has recorded (paid to the dealer directly, never
 * through MarketWave), and how it ended.
 */
@Entity
@Table(name = "preorders")
public class Preorder extends BaseEntity {

    /** Which side of the registration someone is on. */
    public enum Party { BUYER, SELLER }

    /** @param site the dealer's store when the buyer registered on its website as its customer, else null */
    public record Request(UUID adId, UUID sellerId, String title, String slug, String imageUrl, UUID buyerId,
                          String buyerName, String email, String phone, String message, String currency,
                          String firstStageKey, String idempotencyKey, UUID site) {
    }

    public static final int MAX_REASON = 300;

    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "buyer_id", nullable = false, updatable = false)
    private UUID buyerId;

    @Column(name = "buyer_name", nullable = false, updatable = false)
    private String buyerName;

    @Column(name = "email", updatable = false)
    private String email;

    @Column(name = "title", nullable = false, updatable = false)
    private String title;

    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "image_url", updatable = false)
    private String imageUrl;

    @Column(name = "phone", nullable = false, updatable = false)
    private String phone;

    @Column(name = "message", updatable = false)
    private String message;

    /** Reservations from before pre-orders could carry an offer; registrations don't. */
    @Column(name = "offer_amount", updatable = false)
    private BigDecimal offerAmount;

    @Column(name = "currency", updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PreorderStatus status;

    @Column(name = "stage_key", nullable = false)
    private String stageKey;

    @Column(name = "deposit_amount")
    private BigDecimal depositAmount;

    @Column(name = "deposit_reference")
    private String depositReference;

    @Column(name = "deposit_paid_on")
    private LocalDate depositPaidOn;

    /** Why the buyer cancelled or the dealer removed it. */
    @Column(name = "closed_reason")
    private String closedReason;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "site_id", updatable = false)
    private UUID siteId;

    protected Preorder() {
    }

    public Preorder(Request request) {
        super(UuidV7.generate());
        if (request.buyerId().equals(request.sellerId())) {
            throw new BusinessRuleException("OWN_AD", "You cannot pre-order your own vehicle");
        }
        this.adId = request.adId();
        this.sellerId = request.sellerId();
        this.title = request.title();
        this.slug = request.slug();
        this.imageUrl = request.imageUrl();
        this.buyerId = request.buyerId();
        this.buyerName = request.buyerName();
        this.email = request.email();
        this.phone = request.phone().strip();
        this.message = request.message() == null || request.message().isBlank() ? null : request.message().strip();
        this.currency = request.currency();
        this.stageKey = request.firstStageKey();
        this.idempotencyKey = request.idempotencyKey();
        this.siteId = request.site();
        this.status = PreorderStatus.ACTIVE;
    }

    public Party partyOf(UUID userId) {
        if (sellerId.equals(userId)) {
            return Party.SELLER;
        }
        if (buyerId.equals(userId)) {
            return Party.BUYER;
        }
        throw new IllegalArgumentException("Not part of this registration: " + userId);
    }

    public boolean involves(UUID userId) {
        return sellerId.equals(userId) || buyerId.equals(userId);
    }

    public UUID otherParty(UUID userId) {
        return partyOf(userId) == Party.SELLER ? buyerId : sellerId;
    }

    /**
     * The dealer moves this person to a stage. The last stage completes the registration;
     * moving back from it (a mistake) makes it active again. Returns false if already there.
     */
    public boolean moveTo(PreorderStage stage, boolean last) {
        requireHoldingPlace("move");
        if (stage.key().equals(stageKey)) {
            return false;
        }
        stageKey = stage.key();
        status = last ? PreorderStatus.COMPLETED : PreorderStatus.ACTIVE;
        return true;
    }

    /** The dealer notes a deposit the buyer paid them directly. */
    public void recordDeposit(BigDecimal amount, String reference, LocalDate paidOn, LocalDate today) {
        requireHoldingPlace("record a deposit for");
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("INVALID_DEPOSIT", "Enter the amount paid", Map.of("field", "amount"));
        }
        if (paidOn == null || paidOn.isAfter(today)) {
            throw new BadRequestException("INVALID_DEPOSIT", "Enter the day it was paid, today or earlier",
                    Map.of("field", "paidOn"));
        }
        depositAmount = amount;
        depositReference = reference == null || reference.isBlank() ? null : reference.strip();
        depositPaidOn = paidOn;
    }

    public void cancel(String reason, Instant at) {
        close(PreorderStatus.CANCELLED, reason, at);
    }

    public void remove(String reason, Instant at) {
        close(PreorderStatus.REMOVED, reason, at);
    }

    private void close(PreorderStatus outcome, String reason, Instant at) {
        if (status != PreorderStatus.ACTIVE) {
            throw new BusinessRuleException("PREORDER_NOT_ACTIVE",
                    "This registration is " + status.name().toLowerCase() + ", so it can't be " + outcome.name().toLowerCase());
        }
        String why = reason == null || reason.isBlank() ? null : reason.strip();
        if (why != null && why.length() > MAX_REASON) {
            throw new BadRequestException("INVALID_REASON", "Keep the reason under " + MAX_REASON + " characters",
                    Map.of("field", "reason"));
        }
        status = outcome;
        closedReason = why;
        closedAt = at;
    }

    private void requireHoldingPlace(String action) {
        if (!status.holdsPlace()) {
            throw new BusinessRuleException("PREORDER_NOT_ACTIVE",
                    "You can't " + action + " a registration that is " + status.name().toLowerCase());
        }
    }

    public UUID getAdId() { return adId; }
    public UUID getSellerId() { return sellerId; }
    public UUID getBuyerId() { return buyerId; }
    public String getBuyerName() { return buyerName; }
    public String getEmail() { return email; }
    public String getTitle() { return title; }
    public String getSlug() { return slug; }
    public String getImageUrl() { return imageUrl; }
    public String getPhone() { return phone; }
    public String getMessage() { return message; }
    public BigDecimal getOfferAmount() { return offerAmount; }
    public String getCurrency() { return currency; }
    public PreorderStatus getStatus() { return status; }
    public String getStageKey() { return stageKey; }
    public BigDecimal getDepositAmount() { return depositAmount; }
    public String getDepositReference() { return depositReference; }
    public LocalDate getDepositPaidOn() { return depositPaidOn; }
    public String getClosedReason() { return closedReason; }
    public Instant getClosedAt() { return closedAt; }
    public String getIdempotencyKey() { return idempotencyKey; }
    /** Registered on the dealer's own website, by one of its customers. */
    public boolean isFromWebsite() { return siteId != null; }
}
