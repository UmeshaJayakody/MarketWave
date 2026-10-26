package com.marketwave.rental.application;

import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostRepository;
import com.marketwave.rental.domain.RentalReviewRepository;
import com.marketwave.rental.domain.TripReviewRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** An owner's rating counts the reviews of their rental vehicles and of their trip buses together. */
@Component
class HostRatings {

    private final HostRepository hosts;
    private final RentalReviewRepository vehicleReviews;
    private final TripReviewRepository busReviews;

    HostRatings(HostRepository hosts, RentalReviewRepository vehicleReviews, TripReviewRepository busReviews) {
        this.hosts = hosts;
        this.vehicleReviews = vehicleReviews;
        this.busReviews = busReviews;
    }

    /**
     * Under the owner's row lock: their other vehicles and buses may be reviewed at the same time,
     * and each recount waits its turn. Callers lock the reviewed vehicle or bus first.
     */
    void recount(UUID hostId) {
        Host host = hosts.lockById(hostId).flatMap(hosts::findById).orElseThrow();
        RentalReviewRepository.Summary vehicles = vehicleReviews.summarizeHost(hostId);
        RentalReviewRepository.Summary buses = busReviews.summarizeHost(hostId);
        long count = vehicles.count() + buses.count();
        double sum = total(vehicles) + total(buses);
        host.rated(count == 0 ? 0 : sum / count, (int) count);
    }

    private static double total(RentalReviewRepository.Summary summary) {
        return summary.average() == null ? 0 : summary.average() * summary.count();
    }
}
