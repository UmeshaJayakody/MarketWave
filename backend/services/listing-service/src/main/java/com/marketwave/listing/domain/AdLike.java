package com.marketwave.listing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/** A user saved an ad. The composite key makes liking twice impossible. */
@Entity
@Table(name = "ad_likes")
public class AdLike {

    @Embeddable
    public record Key(@Column(name = "user_id") UUID userId, @Column(name = "ad_id") UUID adId) implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AdLike() {
    }

    public AdLike(UUID userId, UUID adId, Instant createdAt) {
        this.id = new Key(userId, adId);
        this.createdAt = createdAt;
    }

    public Key getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
