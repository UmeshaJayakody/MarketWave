package com.marketwave.chat.application.realtime;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.marketwave.chat.application.ChatViews.MessageView;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * What the hub pushes to a user's {@code /user/queue/events}, as JSON with a {@code type}
 * field the browser switches on.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = RealtimeEvent.NewMessage.class, name = "message"),
        @JsonSubTypes.Type(value = RealtimeEvent.MessagesRead.class, name = "read"),
        @JsonSubTypes.Type(value = RealtimeEvent.Typing.class, name = "typing"),
        @JsonSubTypes.Type(value = RealtimeEvent.NotificationReceived.class, name = "notification"),
        @JsonSubTypes.Type(value = RealtimeEvent.AuctionBid.class, name = "bid"),
        @JsonSubTypes.Type(value = RealtimeEvent.AuctionClosed.class, name = "auction-ended")
})
public sealed interface RealtimeEvent {

    /**
     * A message in one of the user's conversations (theirs from another device, or the other side's).
     *
     * @param unread       the receiving user's unread count in this conversation afterwards
     * @param otherReadSeq how far the other side has read (drives "Seen")
     */
    record NewMessage(UUID conversationId, MessageView message, int unread, long otherReadSeq) implements RealtimeEvent {
    }

    /** {@code readerId} has read up to {@code readSeq}; {@code readerUnread} is what is left for them. */
    record MessagesRead(UUID conversationId, UUID readerId, long readSeq, int readerUnread) implements RealtimeEvent {
    }

    record Typing(UUID conversationId, UUID userId) implements RealtimeEvent {
    }

    /** A new highest bid, to everyone watching the auction. {@code endsAt} may have moved later (anti-sniping). */
    record AuctionBid(UUID auctionId, BigDecimal amount, String currency, int bidCount, String leader, Instant endsAt)
            implements RealtimeEvent {
    }

    /** The auction closed: SOLD, RESERVE_NOT_MET or NO_BIDS. */
    record AuctionClosed(UUID auctionId, String outcome, BigDecimal finalPrice) implements RealtimeEvent {
    }

    /** Relayed from notification-service: drives the bell badge and a toast. */
    record NotificationReceived(UUID id, String category, String title, String body, String link, String imageUrl,
                                Instant createdAt) implements RealtimeEvent {
    }
}
