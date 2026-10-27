package com.marketwave.site.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/** A person who works on a store, and in which role. */
@Entity
@Table(name = "store_members")
public class StoreMember {

    @EmbeddedId
    private Key id;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private StoreRole role;

    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    @Embeddable
    public record Key(@Column(name = "store_id") UUID storeId, @Column(name = "user_id") UUID userId) implements Serializable {
    }

    protected StoreMember() {
    }

    public StoreMember(UUID storeId, UUID userId, StoreRole role, Instant addedAt) {
        this.id = new Key(storeId, userId);
        this.role = role;
        this.addedAt = addedAt;
    }

    public UUID storeId() {
        return id.storeId();
    }

    public UUID userId() {
        return id.userId();
    }

    public StoreRole role() {
        return role;
    }

    public Instant addedAt() {
        return addedAt;
    }
}
