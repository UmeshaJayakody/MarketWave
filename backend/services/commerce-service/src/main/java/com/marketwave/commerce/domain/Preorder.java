package com.marketwave.commerce.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

/** A buyer's request to reserve a vehicle, and where the seller has got with it. */
@Entity
@Table(name = "preorders")
public class Preorder extends BaseEntity {

    public record Request(UUID adId, UUID sellerId, String title, String slug, String imageUrl, UUID buyerId,
                          String buyerName, String phone, String message, BigDecimal offerAmount, String currency,
                          String idempotencyKey) {
    }

    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "buyer_id", nullable = false, updatable = false)
    private UUID buyerId;

    @Column(name = "buyer_name", nullable = false, updatable = false)
    private String buyerName;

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

    @Column(name = "offer_amount", updatable = false)
    private BigDecimal offerAmount;

    @Column(name = "currency", updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PreorderStatus status;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    protected Preorder() {
    }

    public Preorder(Request request) {
        super(UuidV7.generate());
        if (request.buyerId().equals(request.sellerId())) {
            throw new BusinessRuleException("OWN_AD", "You cannot reserve your own vehicle");
        }
        this.adId = request.adId();
        this.sellerId = request.sellerId();
        this.title = request.title();
        this.slug = request.slug();
        this.imageUrl = request.imageUrl();
        this.buyerId = request.buyerId();
        this.buyerName = request.buyerName();
        this.phone = request.phone().strip();
        this.message = request.message() == null || request.message().isBlank() ? null : request.message().strip();
        this.offerAmount = request.offerAmount();
        this.currency = request.currency();
        this.idempotencyKey = request.idempotencyKey();
        this.status = PreorderStatus.NEW;
    }

    public PreorderStatus.Party partyOf(UUID userId) {
        if (sellerId.equals(userId)) {
            return PreorderStatus.Party.SELLER;
        }
        if (buyerId.equals(userId)) {
            return PreorderStatus.Party.BUYER;
        }
        throw new IllegalArgumentException("Not part of this reservation: " + userId);
    }

    public boolean involves(UUID userId) {
        return sellerId.equals(userId) || buyerId.equals(userId);
    }

    /** Moves it on, if the rules let this party make that move. Returns false when it is already there. */
    public boolean moveTo(PreorderStatus next, UUID by) {
        if (status == next) {
            return false;
        }
        if (!status.canMoveTo(next, partyOf(by))) {
            throw new BusinessRuleException("INVALID_PREORDER_TRANSITION",
                    "A reservation that is " + status.name().toLowerCase() + " cannot be marked " + next.name().toLowerCase());
        }
        status = next;
        return true;
    }

    public UUID otherParty(UUID userId) {
        return partyOf(userId) == PreorderStatus.Party.SELLER ? buyerId : sellerId;
    }

    public UUID getAdId() { return adId; }
    public UUID getSellerId() { return sellerId; }
    public UUID getBuyerId() { return buyerId; }
    public String getBuyerName() { return buyerName; }
    public String getTitle() { return title; }
    public String getSlug() { return slug; }
    public String getImageUrl() { return imageUrl; }
    public String getPhone() { return phone; }
    public String getMessage() { return message; }
    public BigDecimal getOfferAmount() { return offerAmount; }
    public String getCurrency() { return currency; }
    public PreorderStatus getStatus() { return status; }
    public String getIdempotencyKey() { return idempotencyKey; }
}
