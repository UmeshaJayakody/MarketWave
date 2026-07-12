package com.marketwave.commerce.domain;

import com.marketwave.commons.core.id.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/** One change to a wallet: bought, used for an ad, or given back. Never changed afterwards. */
@Entity
@Table(name = "credit_ledger")
public class LedgerEntry implements Persistable<UUID> {

    public enum Reason { PURCHASE, RESERVED, RELEASED }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "category_id", nullable = false, updatable = false)
    private int categoryId;

    @Column(name = "change", nullable = false, updatable = false)
    private int change;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, updatable = false)
    private Reason reason;

    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;

    @Column(name = "ad_id", updatable = false)
    private UUID adId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Transient
    private boolean stored;

    protected LedgerEntry() {
    }

    private LedgerEntry(UUID userId, int categoryId, int change, Reason reason, UUID paymentId, UUID adId, Instant at) {
        this.id = UuidV7.generate();
        this.userId = userId;
        this.categoryId = categoryId;
        this.change = change;
        this.reason = reason;
        this.paymentId = paymentId;
        this.adId = adId;
        this.createdAt = at;
    }

    public static LedgerEntry purchase(UUID userId, int categoryId, int slots, UUID paymentId, Instant at) {
        return new LedgerEntry(userId, categoryId, slots, Reason.PURCHASE, paymentId, null, at);
    }

    public static LedgerEntry reserved(UUID userId, int categoryId, UUID adId, Instant at) {
        return new LedgerEntry(userId, categoryId, -1, Reason.RESERVED, null, adId, at);
    }

    public static LedgerEntry released(UUID userId, int categoryId, UUID adId, Instant at) {
        return new LedgerEntry(userId, categoryId, 1, Reason.RELEASED, null, adId, at);
    }

    @PostLoad
    @PostPersist
    void markStored() {
        stored = true;
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @Override
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public int getCategoryId() { return categoryId; }
    public int getChange() { return change; }
    public Reason getReason() { return reason; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getAdId() { return adId; }
    public Instant getCreatedAt() { return createdAt; }
}
