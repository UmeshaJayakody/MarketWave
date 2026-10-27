package com.marketwave.station.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One person's stars and words about a station (one each; writing again edits it), and the owner's reply. */
@Entity
@Table(name = "reviews")
public class Review extends BaseEntity {

    @Column(name = "station_id", nullable = false, updatable = false)
    private UUID stationId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private UUID authorId;

    @Column(name = "author_name", nullable = false)
    private String authorName;

    @Column(name = "rating", nullable = false)
    private int rating;

    @Column(name = "comment")
    private String comment;

    @Column(name = "reply")
    private String reply;

    @Column(name = "replied_at")
    private Instant repliedAt;

    @Column(name = "hidden", nullable = false)
    private boolean hidden;

    protected Review() {
    }

    public Review(UUID stationId, UUID authorId, String authorName, int rating, String comment) {
        super(UuidV7.generate());
        this.stationId = stationId;
        this.authorId = authorId;
        this.authorName = authorName == null || authorName.isBlank() ? "A customer" : authorName.strip();
        edit(rating, comment);
    }

    public void edit(int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new BadRequestException("INVALID_RATING", "Give 1 to 5 stars");
        }
        if (comment != null && comment.strip().length() > 1000) {
            throw new BadRequestException("COMMENT_TOO_LONG", "Keep the review to 1000 characters");
        }
        this.rating = rating;
        this.comment = comment == null || comment.isBlank() ? null : comment.strip();
    }

    /** The owner's answer; an empty one removes it. */
    public void reply(String text, Instant now) {
        if (text != null && text.strip().length() > 1000) {
            throw new BadRequestException("REPLY_TOO_LONG", "Keep the reply to 1000 characters");
        }
        boolean empty = text == null || text.isBlank();
        this.reply = empty ? null : text.strip();
        this.repliedAt = empty ? null : now;
    }

    /** Taken down by a moderator: no longer shown or counted. */
    public void hide() {
        this.hidden = true;
    }

    public UUID getStationId() { return stationId; }
    public UUID getAuthorId() { return authorId; }
    public String getAuthorName() { return authorName; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public String getReply() { return reply; }
    public Instant getRepliedAt() { return repliedAt; }
    public boolean isHidden() { return hidden; }
}
