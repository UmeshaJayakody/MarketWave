package com.marketwave.station;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Service, wash and EV charging stations: their owners' profiles (approved once by an admin),
 * the finder's map search, offers, reviews, and bookings of a time.
 */
@SpringBootApplication
public class StationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(StationServiceApplication.class, args);
    }
}
