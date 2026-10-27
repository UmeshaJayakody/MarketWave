package com.marketwave.chat.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * @param allowedOriginPatterns pages allowed to open the WebSocket (the Origin header of the handshake)
 * @param newConversationsPerDay how many sellers one buyer may contact per 24 hours (anti-spam)
 */
@ConfigurationProperties("marketwave.chat")
public record ChatProperties(List<String> allowedOriginPatterns, int newConversationsPerDay) {

    public ChatProperties {
        allowedOriginPatterns = allowedOriginPatterns == null ? List.of("http://localhost:3000") : List.copyOf(allowedOriginPatterns);
        newConversationsPerDay = newConversationsPerDay <= 0 ? 30 : newConversationsPerDay;
    }
}
