package org.motionstack.marketwave.chatservice.dto;

import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class ConversationResponse {
    private UUID id;
    private UUID adId;
    private UUID orderRequestId;
    private UUID buyerId;
    private UUID sellerId;
    private String lastMessage;
    private Instant lastMessageAt;
    private Integer buyerUnread;
    private Integer sellerUnread;
    private Instant createdAt;
}
