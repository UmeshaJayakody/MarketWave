package org.motionstack.marketwave.chatservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MessageCreateRequest {
    @NotBlank
    private String content;
    private String messageType = "TEXT";
    private String attachmentUrl;
}
