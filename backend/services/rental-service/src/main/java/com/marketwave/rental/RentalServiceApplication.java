package com.marketwave.rental;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Vehicle rentals: owners' profiles, vehicles approved once by an admin, search by place and
 * dates, bookings with or without a driver, the days each vehicle is taken, and reviews.
 */
@SpringBootApplication
public class RentalServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RentalServiceApplication.class, args);
    }
}
