package com.marketwave.assistant.domain;

/** One message of a chat as the model reads it again: who said it and what. */
public record Turn(Role role, String text) {

    public enum Role { USER, ASSISTANT }
}
