package com.marketwave.assistant.application;

import com.marketwave.assistant.domain.Card;

import java.util.UUID;

/** What the page receives while an answer is written, in order: started, words and cards, then done or failed. */
public sealed interface ReplyEvent {

    /** The chat the question went into (a new one on a first question). */
    record Started(UUID conversationId, String title) implements ReplyEvent {
    }

    record Text(String text) implements ReplyEvent {
    }

    record Found(Card card) implements ReplyEvent {
    }

    /**
     * @param offline the model couldn't answer, so this was search and help without it
     * @param remainingToday questions left today
     */
    record Done(UUID messageId, boolean offline, int remainingToday) implements ReplyEvent {
    }

    record Failed(String message) implements ReplyEvent {
    }
}
