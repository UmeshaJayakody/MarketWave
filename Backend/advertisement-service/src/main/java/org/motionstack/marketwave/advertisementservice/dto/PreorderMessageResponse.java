package org.motionstack.marketwave.advertisementservice.dto;

import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class PreorderMessageResponse {
    private UUID id;
    private UUID preorderId;
    private UUID senderUserId;
    private String message;
    private Instant createdAt;
}
