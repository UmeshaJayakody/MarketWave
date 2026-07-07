package com.marketwave.chat.domain.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Someone wrote in a conversation. notification-service may email the recipient about it;
 * {@code recipientConnected} says whether they had the app open when it was sent (they saw it
 * arrive live, so there is no need to email them).
 */
public record MessageSent(
        UUID conversationId,
        UUID messageId,
        long seq,
        UUID adId,
        String adTitle,
        String adSlug,
        UUID senderId,
        String senderName,
        UUID recipientId,
        String preview,
        boolean recipientConnected,
        Instant sentAt) implements ChatEvent {
}
