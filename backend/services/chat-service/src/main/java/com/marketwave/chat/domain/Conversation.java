package com.marketwave.chat.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A buyer asking a seller about one ad: one conversation per (ad, buyer). It numbers its
 * messages and keeps each side's read position and unread count, so inboxes and badges are
 * single-row reads.
 * <p>
 * Appending and reading change the same counters from both sides, so the service loads the
 * row with a pessimistic lock ({@code SELECT ... FOR UPDATE}) first: two people replying at
 * the same moment queue for a few milliseconds instead of one of them getting an
 * optimistic-lock error for a message they typed.
 */
@Entity
@Table(name = "conversations")
public class Conversation extends BaseEntity {

    public enum Side { BUYER, SELLER }

    /**
     * What the conversation is about: an ad, a vehicle for rent, or a trip bus (its owner or
     * operator is the "seller").
     */
    public enum Subject { AD, RENTAL, TRIP }

    /** The ad as the buyer saw it when they first wrote. */
    public record AdSnapshot(UUID adId, String title, String slug, String imageUrl, BigDecimal price, String currency) {
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, updatable = false)
    private Subject subject = Subject.AD;

    @Column(name = "ad_id", nullable = false, updatable = false)
    private UUID adId;

    @Column(name = "buyer_id", nullable = false, updatable = false)
    private UUID buyerId;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "store_id", updatable = false)
    private UUID storeId;

    /** The dealer's store when the buyer wrote from its website, as its customer. */
    @Column(name = "buyer_site_id", updatable = false)
    private UUID buyerSiteId;

    @Column(name = "ad_title", nullable = false, updatable = false)
    private String adTitle;

    @Column(name = "ad_slug", nullable = false, updatable = false)
    private String adSlug;

    @Column(name = "ad_image_url", updatable = false)
    private String adImageUrl;

    @Column(name = "ad_price", updatable = false)
    private BigDecimal adPrice;

    @Column(name = "ad_currency", updatable = false)
    private String adCurrency;

    @Column(name = "buyer_name", nullable = false)
    private String buyerName;

    @Column(name = "seller_name", nullable = false)
    private String sellerName;

    @Column(name = "last_seq", nullable = false)
    private long lastSeq;

    @Column(name = "last_message_at", nullable = false)
    private Instant lastMessageAt;

    @Column(name = "last_message_preview")
    private String lastMessagePreview;

    @Column(name = "last_message_sender_id")
    private UUID lastMessageSenderId;

    @Column(name = "buyer_read_seq", nullable = false)
    private long buyerReadSeq;

    @Column(name = "seller_read_seq", nullable = false)
    private long sellerReadSeq;

    @Column(name = "buyer_unread", nullable = false)
    private int buyerUnread;

    @Column(name = "seller_unread", nullable = false)
    private int sellerUnread;

    protected Conversation() {
    }

    public Conversation(AdSnapshot ad, UUID buyerId, String buyerName, UUID sellerId, String sellerName, UUID storeId,
                        Instant openedAt) {
        this(ad, buyerId, buyerName, sellerId, sellerName, storeId, null, openedAt);
    }

    /** @param buyerSite the store whose website the buyer wrote from (its customer), or null on MarketWave */
    public Conversation(AdSnapshot ad, UUID buyerId, String buyerName, UUID sellerId, String sellerName, UUID storeId,
                        UUID buyerSite, Instant openedAt) {
        super(UuidV7.generate());
        if (Objects.equals(buyerId, sellerId)) {
            throw new BusinessRuleException("OWN_AD", "You can't message yourself about your own vehicle");
        }
        this.adId = ad.adId();
        this.adTitle = ad.title();
        this.adSlug = ad.slug();
        this.adImageUrl = ad.imageUrl();
        this.adPrice = ad.price();
        this.adCurrency = ad.currency();
        this.buyerId = buyerId;
        this.buyerName = buyerName;
        this.sellerId = sellerId;
        this.sellerName = sellerName;
        this.storeId = storeId;
        this.buyerSiteId = buyerSite;
        this.lastMessageAt = openedAt;
    }

    /** Someone asks the owner of a vehicle for rent (RENTAL) or the operator of a trip bus (TRIP) about it. */
    public static Conversation aboutRental(Subject subject, AdSnapshot vehicle, UUID renterId, String renterName, UUID ownerId,
                                           String ownerName, Instant openedAt) {
        if (subject == Subject.AD) {
            throw new IllegalArgumentException("An ad's conversation is opened with the constructor");
        }
        Conversation conversation = new Conversation(vehicle, renterId, renterName, ownerId, ownerName, null, openedAt);
        conversation.subject = subject;
        return conversation;
    }

    public boolean hasParticipant(UUID userId) {
        return buyerId.equals(userId) || sellerId.equals(userId);
    }

    public Side sideOf(UUID userId) {
        if (buyerId.equals(userId)) {
            return Side.BUYER;
        }
        if (sellerId.equals(userId)) {
            return Side.SELLER;
        }
        throw new IllegalArgumentException("Not part of this conversation: " + userId);
    }

    public UUID otherParty(UUID userId) {
        return sideOf(userId) == Side.BUYER ? sellerId : buyerId;
    }

    /**
     * Adds a message from one side: it gets the next number, becomes the inbox preview and
     * counts as unread for the other side. Replying also means the sender has read everything
     * before it. Call with the row locked.
     */
    public Message append(UUID senderId, UUID clientMessageId, String text, Instant at) {
        Side side = sideOf(senderId);
        String body = MessageText.normalize(text);
        lastSeq++;
        lastMessageAt = at;
        lastMessagePreview = MessageText.preview(body);
        lastMessageSenderId = senderId;
        if (side == Side.BUYER) {
            sellerUnread++;
            buyerReadSeq = lastSeq;
            buyerUnread = 0;
        } else {
            buyerUnread++;
            sellerReadSeq = lastSeq;
            sellerUnread = 0;
        }
        return new Message(getId(), lastSeq, senderId, clientMessageId, body, at);
    }

    /**
     * Moves the reader's position forward to {@code seq} (never backward, never past the last
     * message). {@code unreadAfter} is how many of the other side's messages come after it,
     * counted by the caller. Returns false when nothing changed.
     */
    public boolean markRead(UUID readerId, long seq, int unreadAfter) {
        long target = Math.min(seq, lastSeq);
        if (target <= readSeqOf(readerId)) {
            return false;
        }
        if (sideOf(readerId) == Side.BUYER) {
            buyerReadSeq = target;
            buyerUnread = unreadAfter;
        } else {
            sellerReadSeq = target;
            sellerUnread = unreadAfter;
        }
        return true;
    }

    public long readSeqOf(UUID userId) {
        return sideOf(userId) == Side.BUYER ? buyerReadSeq : sellerReadSeq;
    }

    public int unreadFor(UUID userId) {
        return sideOf(userId) == Side.BUYER ? buyerUnread : sellerUnread;
    }

    /** The other side's name as {@code userId} sees it: for a dealer's ad, the buyer sees the store. */
    public String otherPartyName(UUID userId) {
        return sideOf(userId) == Side.BUYER ? sellerName : buyerName;
    }

    public void renameParticipant(UUID userId, String displayName) {
        if (buyerId.equals(userId)) {
            buyerName = displayName;
        }
        // A dealer's conversations show the store's name, not the staff member's.
        if (sellerId.equals(userId) && storeId == null) {
            sellerName = displayName;
        }
    }

    public Subject getSubject() { return subject; }
    public UUID getAdId() { return adId; }
    public UUID getBuyerId() { return buyerId; }
    public UUID getSellerId() { return sellerId; }
    public UUID getStoreId() { return storeId; }
    /** The buyer wrote from the dealer's own website. */
    public boolean isFromWebsite() { return buyerSiteId != null; }
    public String getAdTitle() { return adTitle; }
    public String getAdSlug() { return adSlug; }
    public String getAdImageUrl() { return adImageUrl; }
    public BigDecimal getAdPrice() { return adPrice; }
    public String getAdCurrency() { return adCurrency; }
    public String getBuyerName() { return buyerName; }
    public String getSellerName() { return sellerName; }
    public long getLastSeq() { return lastSeq; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public String getLastMessagePreview() { return lastMessagePreview; }
    public UUID getLastMessageSenderId() { return lastMessageSenderId; }
}
