package com.marketwave.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Who to email and whether we may, from identity events. */
@Entity
@Table(name = "recipients")
public class Recipient {

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "email")
    private String email;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "suspended", nullable = false)
    private boolean suspended;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Recipient() {
    }

    public Recipient(UUID userId, Instant at) {
        this.userId = userId;
        this.updatedAt = at;
    }

    public void registered(String email, String displayName, boolean verified, Instant at) {
        this.email = email;
        this.displayName = Texts.fit(displayName, 80);
        this.emailVerified = this.emailVerified || verified;
        this.updatedAt = at;
    }

    public void emailVerified(String email, Instant at) {
        if (email != null) {
            this.email = email;
        }
        this.emailVerified = true;
        this.updatedAt = at;
    }

    public void renamed(String displayName, Instant at) {
        this.displayName = Texts.fit(displayName, 80);
        this.updatedAt = at;
    }

    public void suspended(boolean suspended, Instant at) {
        this.suspended = suspended;
        this.updatedAt = at;
    }

    /** Only confirmed addresses of active accounts get email. */
    public boolean canBeEmailed() {
        return email != null && emailVerified && !suspended;
    }

    public UUID getUserId() { return userId; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }
    public boolean isEmailVerified() { return emailVerified; }
    public boolean isSuspended() { return suspended; }
}
