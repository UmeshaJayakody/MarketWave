package org.motionstack.marketwave.chatservice.dto;

import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class MessageResponse {
    private UUID id;
    private UUID conversationId;
    private UUID senderId;
    private String content;
    private String messageType;
    private String attachmentUrl;
    private Boolean isRead;
    private Instant createdAt;
}
