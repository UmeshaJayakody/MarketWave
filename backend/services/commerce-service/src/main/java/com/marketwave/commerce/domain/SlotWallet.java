package com.marketwave.commerce.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/** Paid slots a person has left in one category. Changed only while its row is locked. */
@Entity
@Table(name = "slot_wallets")
public class SlotWallet {

    @Embeddable
    public record Key(@Column(name = "user_id") UUID userId, @Column(name = "category_id") int categoryId)
            implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "credits", nullable = false)
    private int credits;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected SlotWallet() {
    }

    public void add(int slots, Instant at) {
        if (slots <= 0) {
            throw new IllegalArgumentException("Add at least one slot");
        }
        credits += slots;
        updatedAt = at;
    }

    /** Takes one credit; false when there is none. */
    public boolean take(Instant at) {
        if (credits == 0) {
            return false;
        }
        credits--;
        updatedAt = at;
        return true;
    }

    public UUID userId() { return id.userId(); }
    public int categoryId() { return id.categoryId(); }
    public int credits() { return credits; }
}
