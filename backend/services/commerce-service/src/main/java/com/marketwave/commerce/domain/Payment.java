package com.marketwave.commerce.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One purchase. PENDING until the gateway reports back, then final: a payment never moves
 * from SUCCEEDED to anything else, so a late or repeated notification cannot undo it.
 */
@Entity
@Table(name = "payments")
public class Payment extends BaseEntity {

    public enum Status { PENDING, SUCCEEDED, FAILED, CANCELLED }

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "category_id", nullable = false, updatable = false)
    private int categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "product", nullable = false, updatable = false)
    private SlotPack product;

    @Column(name = "quantity", nullable = false, updatable = false)
    private int quantity;

    @Column(name = "amount", nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Column(name = "gateway", nullable = false, updatable = false)
    private String gateway;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false)
    private String requestHash;

    @Column(name = "gateway_reference")
    private String gatewayReference;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected Payment() {
    }

    public Payment(UUID userId, int categoryId, SlotPack product, BigDecimal amount, String currency, String gateway,
                   String idempotencyKey, String requestHash) {
        super(UuidV7.generate());
        this.userId = userId;
        this.categoryId = categoryId;
        this.product = product;
        this.quantity = product.quantity();
        this.amount = amount;
        this.currency = currency;
        this.gateway = gateway;
        this.status = Status.PENDING;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }

    /** Returns false if the payment had already been settled (a duplicate notification). */
    public boolean succeeded(String reference, Instant at) {
        return settle(Status.SUCCEEDED, reference, null, at);
    }

    public boolean failed(Status outcome, String reference, String reason, Instant at) {
        if (outcome != Status.FAILED && outcome != Status.CANCELLED) {
            throw new IllegalArgumentException("Not a failure: " + outcome);
        }
        return settle(outcome, reference, reason, at);
    }

    private boolean settle(Status outcome, String reference, String reason, Instant at) {
        if (status != Status.PENDING) {
            return false;
        }
        status = outcome;
        gatewayReference = reference;
        failureReason = reason;
        completedAt = at;
        return true;
    }

    public boolean isPending() {
        return status == Status.PENDING;
    }

    public UUID getUserId() { return userId; }
    public int getCategoryId() { return categoryId; }
    public SlotPack getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getGateway() { return gateway; }
    public Status getStatus() { return status; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestHash() { return requestHash; }
    public String getGatewayReference() { return gatewayReference; }
    public String getFailureReason() { return failureReason; }
    public Instant getCompletedAt() { return completedAt; }
}
