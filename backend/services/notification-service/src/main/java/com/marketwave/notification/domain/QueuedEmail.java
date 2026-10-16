package com.marketwave.notification.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * An email waiting to be sent. Retried with growing pauses when the mail server fails, and
 * given up after {@link #MAX_ATTEMPTS}; skipped (not failed) when the person cannot or should
 * not be emailed by the time it is due.
 */
@Entity
@Table(name = "email_queue")
public class QueuedEmail extends BaseEntity {

    public enum Delivery { IMMEDIATE, DIGEST }

    public enum Status { PENDING, SENT, SKIPPED, FAILED }

    public static final int MAX_ATTEMPTS = 5;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, updatable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery", nullable = false, updatable = false)
    private Delivery delivery;

    @Column(name = "subject", nullable = false, updatable = false)
    private String subject;

    @Column(name = "headline", nullable = false, updatable = false)
    private String headline;

    @Column(name = "body", updatable = false)
    private String body;

    @Column(name = "link", updatable = false)
    private String link;

    @Column(name = "action_text", updatable = false)
    private String actionText;

    /** The vehicle's photo, when the email is about one. */
    @Column(name = "image_url", updatable = false)
    private String imageUrl;

    @Column(name = "throttle_key", updatable = false)
    private String throttleKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "send_after", nullable = false)
    private Instant sendAfter;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected QueuedEmail() {
    }

    public QueuedEmail(UUID userId, Category category, Delivery delivery, String subject, String headline, String body,
                       String link, String actionText, String throttleKey, Instant sendAfter) {
        this(userId, category, delivery, subject, headline, body, link, actionText, null, throttleKey, sendAfter);
    }

    public QueuedEmail(UUID userId, Category category, Delivery delivery, String subject, String headline, String body,
                       String link, String actionText, String imageUrl, String throttleKey, Instant sendAfter) {
        super(UuidV7.generate());
        this.userId = userId;
        this.category = category;
        this.delivery = delivery;
        this.subject = Texts.fit(subject, 200);
        this.headline = Texts.fit(headline, 200);
        this.body = Texts.fit(body, 1000);
        this.link = link;
        this.actionText = actionText;
        this.imageUrl = imageUrl != null && imageUrl.length() <= 500 ? imageUrl : null;
        this.throttleKey = throttleKey;
        this.status = Status.PENDING;
        this.sendAfter = sendAfter;
    }

    public void sent(Instant at) {
        status = Status.SENT;
        sentAt = at;
        attempts++;
    }

    public void skipped(String reason, Instant at) {
        status = Status.SKIPPED;
        lastError = Texts.fit(reason, 500);
        sentAt = at;
    }

    /** Tries again after 1, 4, 9, 16 minutes; then gives up. */
    public void failed(String error, Instant at) {
        attempts++;
        lastError = Texts.fit(error, 500);
        if (attempts >= MAX_ATTEMPTS) {
            status = Status.FAILED;
        } else {
            sendAfter = at.plus(Duration.ofMinutes((long) attempts * attempts));
        }
    }

    public UUID getUserId() { return userId; }
    public Category getCategory() { return category; }
    public Delivery getDelivery() { return delivery; }
    public String getSubject() { return subject; }
    public String getHeadline() { return headline; }
    public String getBody() { return body; }
    public String getLink() { return link; }
    public String getActionText() { return actionText; }
    public String getImageUrl() { return imageUrl; }
    public String getThrottleKey() { return throttleKey; }
    public Status getStatus() { return status; }
    public Instant getSendAfter() { return sendAfter; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getSentAt() { return sentAt; }
}
