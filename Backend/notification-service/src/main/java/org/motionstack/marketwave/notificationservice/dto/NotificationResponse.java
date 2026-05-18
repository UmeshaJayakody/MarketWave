package org.motionstack.marketwave.notificationservice.dto;

import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class NotificationResponse {
    private UUID id;
    private UUID userId;
    private String type;
    private String title;
    private String message;
    private String data;
    private String actionUrl;
    private Boolean isRead;
    private Instant createdAt;
}
