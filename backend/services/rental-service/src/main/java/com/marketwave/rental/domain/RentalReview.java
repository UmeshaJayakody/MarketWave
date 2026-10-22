package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A renter's stars and words about a vehicle they rented, one per booking (writing again edits
 * it), and the owner's reply. It counts towards the vehicle's and the owner's ratings.
 */
@Entity
@Table(name = "rental_reviews")
public class RentalReview extends BaseEntity {

    @Column(name = "booking_id", nullable = false, updatable = false)
    private UUID bookingId;

    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private UUID vehicleId;

    @Column(name = "host_id", nullable = false, updatable = false)
    private UUID hostId;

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

    protected RentalReview() {
    }

    public RentalReview(RentalBooking booking, String authorName, int rating, String comment) {
        super(UuidV7.generate());
        this.bookingId = booking.getId();
        this.vehicleId = booking.getVehicleId();
        this.hostId = booking.getHostId();
        this.authorId = booking.getRenterId();
        this.authorName = authorName == null || authorName.isBlank() ? "A renter" : authorName.strip();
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

    public UUID getBookingId() { return bookingId; }
    public UUID getVehicleId() { return vehicleId; }
    public UUID getHostId() { return hostId; }
    public UUID getAuthorId() { return authorId; }
    public String getAuthorName() { return authorName; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public String getReply() { return reply; }
    public Instant getRepliedAt() { return repliedAt; }
    public boolean isHidden() { return hidden; }
}
