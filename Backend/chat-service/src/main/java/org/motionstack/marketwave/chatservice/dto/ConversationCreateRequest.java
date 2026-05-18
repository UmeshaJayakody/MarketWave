package org.motionstack.marketwave.chatservice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class ConversationCreateRequest {
    @NotNull
    private UUID sellerId;
    private UUID adId;
    private UUID orderRequestId;
}
