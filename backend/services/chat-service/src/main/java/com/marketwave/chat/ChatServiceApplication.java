package com.marketwave.chat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Conversations between buyers and sellers about an ad, and the platform's one WebSocket
 * hub: it pushes new messages, read receipts and typing to chat participants, and relays
 * notifications from notification-service, to whichever hub instance holds each user's
 * connection.
 */
@SpringBootApplication
public class ChatServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChatServiceApplication.class, args);
    }
}
