package com.marketwave.commerce.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Whether a seller takes reservations for one of their ads, and what they want buyers to know. */
@Entity
@Table(name = "preorder_settings")
public class PreorderSetting {

    @Id
    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "note")
    private String note;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PreorderSetting() {
    }

    public PreorderSetting(UUID adId) {
        this.adId = adId;
    }

    public void change(boolean enabled, String note, Instant at) {
        this.enabled = enabled;
        this.note = note == null || note.isBlank() ? null : note.strip();
        this.updatedAt = at;
    }

    public UUID getAdId() { return adId; }
    public boolean isEnabled() { return enabled; }
    public String getNote() { return note; }
}
