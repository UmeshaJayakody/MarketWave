package com.marketwave.chat.api;

import com.marketwave.chat.application.ConversationService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;

/** STOMP frames from browsers: {@code SEND /app/typing {"conversationId": "..."}}. */
@Controller
public class TypingController {

    public record TypingFrame(UUID conversationId) {
    }

    private final ConversationService conversations;

    public TypingController(ConversationService conversations) {
        this.conversations = conversations;
    }

    @MessageMapping("/typing")
    void typing(@Payload TypingFrame frame, Principal user) {
        if (frame != null && frame.conversationId() != null) {
            conversations.typing(UUID.fromString(user.getName()), frame.conversationId());
        }
    }
}
