package com.marketwave.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Turns what happens elsewhere (an ad approved, a saved search matched, a message while you
 * were away) into in-app notifications and emails, as each person prefers. It only consumes
 * events; no other service calls it.
 */
@SpringBootApplication
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
