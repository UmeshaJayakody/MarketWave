package com.marketwave.commerce;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Money and commitments: the ad slots behind every published ad (a free monthly allowance,
 * then paid credits), payments through PayHere, and, built on the same listings, preorders
 * and auctions.
 */
@SpringBootApplication
public class CommerceServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CommerceServiceApplication.class, args);
    }
}
