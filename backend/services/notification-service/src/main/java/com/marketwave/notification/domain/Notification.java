package com.marketwave.notification.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One item in a person's notification feed. */
@Entity
@Table(name = "notifications")
public class Notification extends BaseEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, updatable = false)
    private Category category;

    @Column(name = "type", nullable = false, updatable = false)
    private String type;

    @Column(name = "title", nullable = false, updatable = false)
    private String title;

    @Column(name = "body", updatable = false)
    private String body;

    @Column(name = "link", updatable = false)
    private String link;

    @Column(name = "image_url", updatable = false)
    private String imageUrl;

    @Column(name = "source_event_id", nullable = false, updatable = false)
    private UUID sourceEventId;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(UUID userId, Category category, String type, String title, String body, String link,
                        String imageUrl, UUID sourceEventId) {
        super(UuidV7.generate());
        this.userId = userId;
        this.category = category;
        this.type = type;
        this.title = Texts.fit(title, 200);
        this.body = Texts.fit(body, 500);
        this.link = link;
        this.imageUrl = imageUrl;
        this.sourceEventId = sourceEventId;
    }

    public void markRead(Instant at) {
        if (readAt == null) {
            readAt = at;
        }
    }

    public boolean isRead() {
        return readAt != null;
    }

    public UUID getUserId() { return userId; }
    public Category getCategory() { return category; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getLink() { return link; }
    public String getImageUrl() { return imageUrl; }
    public UUID getSourceEventId() { return sourceEventId; }
    public Instant getReadAt() { return readAt; }
}
