package com.marketwave.assistant.domain;

/** A piece of an answer as the model streams it: words, something a tool found, a tool used, or what it cost. */
public sealed interface AnswerPart {

    record Text(String text) implements AnswerPart {
    }

    record Found(Card card) implements AnswerPart {
    }

    /** The model used a tool (kept with the answer, and counted). */
    record Looked(String tool) implements AnswerPart {
    }

    /** Tokens read and written, when the model reports them (usually once, at the end). */
    record Usage(int promptTokens, int completionTokens) implements AnswerPart {
    }
}
