package com.marketwave.assistant.application;

import com.marketwave.assistant.domain.Card;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AssistantViews {

    private AssistantViews() {
    }

    public record ConversationSummary(UUID id, String title, Instant updatedAt) {
    }

    public record MessageView(UUID id, String role, String text, List<Card> cards, Instant createdAt) {
    }

    public record ConversationView(UUID id, String title, List<MessageView> messages) {
    }

    /**
     * @param available the model is answering (otherwise answers are search and help only)
     * @param perDay    questions a day for this visitor
     */
    public record StatusView(boolean available, boolean signedIn, int perDay, int remainingToday) {
    }
}
