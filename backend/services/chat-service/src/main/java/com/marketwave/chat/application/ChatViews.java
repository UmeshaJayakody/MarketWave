package com.marketwave.chat.application;

import com.marketwave.chat.domain.Conversation;
import com.marketwave.chat.domain.Message;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** What the API returns. Every view is from one participant's point of view. */
public final class ChatViews {

    private ChatViews() {
    }

    /**
     * @param subject AD, RENTAL for a vehicle for rent (then {@code price} is its daily rate), or TRIP
     *                for a trip bus (its rate per kilometre)
     */
    public record AdRef(UUID id, String slug, String title, String imageUrl, BigDecimal price, String currency, String subject) {
    }

    /** The person (or store) on the other side; {@code website} for a buyer who wrote from the dealer's own site. */
    public record Party(UUID id, String name, boolean store, boolean website) {
    }

    /** An inbox row. */
    public record ConversationSummary(UUID id, String role, AdRef ad, Party other, String lastMessagePreview,
                                      Instant lastMessageAt, boolean lastMessageMine, int unread) {
    }

    /**
     * @param myReadSeq    how far the viewer has read
     * @param otherReadSeq how far the other side has read: the viewer's messages up to it are "Seen"
     */
    public record ConversationView(UUID id, String role, AdRef ad, Party other, long lastSeq, long myReadSeq,
                                   long otherReadSeq, int unread, boolean otherConnected, Instant createdAt) {
    }

    public record MessageView(UUID id, UUID conversationId, long seq, UUID senderId, UUID clientMessageId, String body,
                              Instant sentAt) {
    }

    public record UnreadSummary(long conversations) {
    }

    public record ReadState(UUID conversationId, long readSeq, int unread) {
    }

    static AdRef ad(Conversation c) {
        return new AdRef(c.getAdId(), c.getAdSlug(), c.getAdTitle(), c.getAdImageUrl(), c.getAdPrice(), c.getAdCurrency(),
                c.getSubject().name());
    }

    static Party other(Conversation c, UUID viewerId) {
        UUID otherId = c.otherParty(viewerId);
        boolean store = otherId.equals(c.getSellerId()) && c.getStoreId() != null;
        boolean website = otherId.equals(c.getBuyerId()) && c.isFromWebsite();
        return new Party(otherId, c.otherPartyName(viewerId), store, website);
    }

    static ConversationSummary summary(Conversation c, UUID viewerId) {
        return new ConversationSummary(c.getId(), c.sideOf(viewerId).name(), ad(c), other(c, viewerId),
                c.getLastMessagePreview(), c.getLastMessageAt(), viewerId.equals(c.getLastMessageSenderId()),
                c.unreadFor(viewerId));
    }

    static ConversationView view(Conversation c, UUID viewerId, boolean otherConnected) {
        return new ConversationView(c.getId(), c.sideOf(viewerId).name(), ad(c), other(c, viewerId), c.getLastSeq(),
                c.readSeqOf(viewerId), c.readSeqOf(c.otherParty(viewerId)), c.unreadFor(viewerId), otherConnected,
                c.getCreatedAt());
    }

    public static MessageView message(Message m) {
        return new MessageView(m.getId(), m.getConversationId(), m.getSeq(), m.getSenderId(), m.getClientMessageId(),
                m.getBody(), m.getSentAt());
    }
}
