package com.marketwave.commerce.domain;

import com.marketwave.commons.core.id.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/** A note in a registration's thread, between the buyer and the dealer. */
@Entity
@Table(name = "preorder_messages")
public class PreorderMessage implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "preorder_id", nullable = false, updatable = false)
    private UUID preorderId;

    @Column(name = "sender_id", nullable = false, updatable = false)
    private UUID senderId;

    @Column(name = "body", nullable = false, updatable = false)
    private String body;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    /** Sent to everyone registered for the vehicle at once; each person's thread gets a copy. */
    @Column(name = "broadcast", nullable = false, updatable = false)
    private boolean broadcast;

    @Transient
    private boolean stored;

    protected PreorderMessage() {
    }

    public PreorderMessage(UUID preorderId, UUID senderId, String body, Instant sentAt) {
        this(preorderId, senderId, body, sentAt, false);
    }

    public PreorderMessage(UUID preorderId, UUID senderId, String body, Instant sentAt, boolean broadcast) {
        this.id = UuidV7.generate();
        this.preorderId = preorderId;
        this.senderId = senderId;
        this.body = body;
        this.sentAt = sentAt;
        this.broadcast = broadcast;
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
    public UUID getPreorderId() { return preorderId; }
    public UUID getSenderId() { return senderId; }
    public String getBody() { return body; }
    public Instant getSentAt() { return sentAt; }
    public boolean isBroadcast() { return broadcast; }
}
