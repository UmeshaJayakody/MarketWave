package com.marketwave.commerce.domain;

import com.marketwave.commons.core.id.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.hibernate.annotations.ColumnTransformer;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/** A notification from a payment gateway, stored as received with what we made of it. */
@Entity
@Table(name = "payment_webhook_events")
public class WebhookEvent implements Persistable<UUID> {

    public enum Outcome { APPLIED, DUPLICATE, PENDING, BAD_SIGNATURE, UNKNOWN_PAYMENT, AMOUNT_MISMATCH }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "gateway", nullable = false, updatable = false)
    private String gateway;

    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;

    @Column(name = "payload", nullable = false, updatable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "CAST(? AS jsonb)")
    private String payload;

    @Column(name = "signature_valid", nullable = false, updatable = false)
    private boolean signatureValid;

    @Column(name = "outcome", nullable = false, updatable = false)
    private String outcome;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Transient
    private boolean stored;

    protected WebhookEvent() {
    }

    public WebhookEvent(String gateway, UUID paymentId, String payload, boolean signatureValid, Outcome outcome,
                        Instant receivedAt) {
        this.id = UuidV7.generate();
        this.gateway = gateway;
        this.paymentId = paymentId;
        this.payload = payload;
        this.signatureValid = signatureValid;
        this.outcome = outcome.name();
        this.receivedAt = receivedAt;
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
    public String getGateway() { return gateway; }
    public UUID getPaymentId() { return paymentId; }
    public String getPayload() { return payload; }
    public boolean isSignatureValid() { return signatureValid; }
    public String getOutcome() { return outcome; }
    public Instant getReceivedAt() { return receivedAt; }
}
