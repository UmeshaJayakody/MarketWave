package com.marketwave.assistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ask MarketWave: a chat assistant that answers from the marketplace's own data through
 * read-only tools (vehicles, prices, comparisons, dealers, stations, rentals, trip buses, and a
 * signed-in visitor's own things), and from MarketWave's help and guides.
 */
@SpringBootApplication
public class AssistantServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssistantServiceApplication.class, args);
    }
}
