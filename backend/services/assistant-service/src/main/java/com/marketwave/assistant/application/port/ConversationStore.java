package com.marketwave.assistant.application.port;

import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.domain.Turn;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Chats and their messages. A chat belongs to an account, or to an anonymous visitor's key. */
public interface ConversationStore {

    record Conversation(UUID id, UUID userId, String visitorKey, String title, Instant createdAt, Instant updatedAt,
                        Instant expiresAt) {
    }

    record Message(UUID id, Turn.Role role, String text, List<Card> cards, Instant createdAt) {
    }

    /** What an answer cost and who wrote it, kept with the assistant's message. */
    record Written(String model, List<String> tools, Integer promptTokens, Integer completionTokens, boolean offline) {
    }

    Conversation create(UUID userId, String visitorKey, String title, Instant now, Instant expiresAt);

    Optional<Conversation> find(UUID id);

    UUID addQuestion(UUID conversationId, String text, Instant now);

    UUID addAnswer(UUID conversationId, String text, List<Card> cards, Written written, Instant now);

    /** Moves the chat to the top of its owner's list and keeps it for longer. */
    void touch(UUID conversationId, Instant now, Instant expiresAt);

    /** The last {@code limit} messages before now, oldest first, as the model reads them again. */
    List<Turn> recentTurns(UUID conversationId, int limit);

    List<Conversation> forUser(UUID userId, int limit);

    List<Message> messages(UUID conversationId);

    void delete(UUID conversationId);

    int purgeExpired(Instant now);
}
