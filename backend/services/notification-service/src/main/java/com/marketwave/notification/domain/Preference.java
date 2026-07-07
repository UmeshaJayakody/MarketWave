package com.marketwave.notification.domain;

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

/** One person's channel choice for one category. Channels a category does not let you change keep their default. */
@Entity
@Table(name = "notification_preferences")
public class Preference {

    @Embeddable
    public record Key(@Column(name = "user_id") UUID userId,
                      @Enumerated(EnumType.STRING) @Column(name = "category") Category category) implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "in_app", nullable = false)
    private boolean inApp;

    @Column(name = "email", nullable = false)
    private boolean email;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Preference() {
    }

    public Preference(UUID userId, Category category, boolean inApp, boolean email, Instant at) {
        this.id = new Key(userId, category);
        change(inApp, email, at);
    }

    public void change(boolean inApp, boolean email, Instant at) {
        Category category = id.category();
        this.inApp = category.inAppAdjustable() ? inApp : category.inAppByDefault();
        this.email = category.emailAdjustable() ? email : category.emailByDefault();
        this.updatedAt = at;
    }

    public Category category() { return id.category(); }
    public boolean inApp() { return inApp; }
    public boolean email() { return email; }
}
