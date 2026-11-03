package com.marketwave.rental.application;

import com.marketwave.rental.application.RentalViews.HostView;
import com.marketwave.rental.application.RentalViews.ReviewView;
import com.marketwave.rental.domain.Amenity;
import com.marketwave.rental.domain.CrewMember;
import com.marketwave.rental.domain.CrewRole;
import com.marketwave.rental.domain.Trip;
import com.marketwave.rental.domain.TripBus;
import com.marketwave.rental.domain.TripPurpose;
import com.marketwave.rental.domain.TripRequest;
import com.marketwave.rental.domain.TripReview;
import com.marketwave.rental.domain.TripStop;
import com.marketwave.rental.domain.VehicleStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What the trip planner's API returns. */
public final class TripViews {

    private TripViews() {
    }

    public record CrewView(UUID id, CrewRole role, String name, String photoUrl, int yearsExperience, Integer busYears,
                           String licenceClass, Integer accidentFreeYears, boolean firstAidTrained, String languages,
                           String regions, String about) {
        static CrewView of(CrewMember crew) {
            return new CrewView(crew.getId(), crew.getRole(), crew.getName(), crew.getPhotoUrl(), crew.getYearsExperience(),
                    crew.getBusYears(), crew.getLicenceClass(), crew.getAccidentFreeYears(), crew.isFirstAidTrained(),
                    crew.getLanguages(), crew.getRegions(), crew.getAbout());
        }
    }

    /** A bus in the search and on its operator's page. */
    public record BusCard(UUID id, String slug, String name, String make, String model, int year, int seats, String layout,
                          Set<Amenity> amenities, String imageUrl, String city, double latitude, double longitude,
                          Double distanceKm, BigDecimal perKmRate, BigDecimal ratingAverage, int ratingCount,
                          String operatorName, String operatorSlug, String driverName, int driverYears) {
    }

    public record BusSearchResult(List<BusCard> items, int page, boolean hasMore) {
    }

    /** A bus's public page: everything about it and its crew. */
    public record BusDetail(UUID id, String slug, String name, String make, String model, int year, int seats, String layout,
                            Set<Amenity> amenities, List<String> photos, String description, String insurance,
                            String routePermit, LocalDate lastServiceOn, String city, double latitude, double longitude,
                            BigDecimal perKmRate, int minKmPerDay, BigDecimal crewAllowance, String overnightNote,
                            CrewView driver, CrewView conductor, VehicleStatus status, BigDecimal ratingAverage,
                            int ratingCount, HostView operator, UUID ownerId) {
    }

    /** The operator's view of a bus, to edit. */
    public record OwnedBus(UUID id, String slug, String name, String make, String model, int year, int seats, String layout,
                           Set<Amenity> amenities, List<String> photos, String description, String insurance,
                           String routePermit, LocalDate lastServiceOn, String city, double latitude, double longitude,
                           BigDecimal perKmRate, int minKmPerDay, BigDecimal crewAllowance, String overnightNote,
                           UUID driverId, UUID conductorId, VehicleStatus status, String statusReason,
                           BigDecimal ratingAverage, int ratingCount, long version) {
        static OwnedBus of(TripBus bus) {
            return new OwnedBus(bus.getId(), bus.getSlug(), bus.getName(), bus.getMake(), bus.getModel(), bus.getYear(),
                    bus.getSeats(), bus.getLayout(), bus.getAmenities(), bus.getPhotos(), bus.getDescription(),
                    bus.getInsurance(), bus.getRoutePermit(), bus.getLastServiceOn(), bus.getCity(), bus.getLatitude(),
                    bus.getLongitude(), bus.getPerKmRate(), bus.getMinKmPerDay(), bus.getCrewAllowance(),
                    bus.getOvernightNote(), bus.getDriverId(), bus.getConductorId(), bus.getStatus(), bus.getStatusReason(),
                    bus.getRatingAverage(), bus.getRatingCount(), bus.getVersion());
        }
    }

    /** One of the operator's buses in their list. */
    public record BusSummary(UUID id, String slug, String name, int seats, String imageUrl, VehicleStatus status,
                             String statusReason, long waitingRequests) {
    }

    /** The trip planner in numbers, for its front page and the home page. */
    public record TripStats(long buses, long operators, long seats, long towns) {
    }

    /** A bus as other services see it (chat names it in a conversation). */
    public record BusRef(UUID id, UUID ownerId, String name, String slug, String imageUrl, BigDecimal perKmRate,
                         String operatorName, boolean available) {
    }

    /** A bus waiting for an admin. */
    public record PendingBus(UUID id, String slug, String name, String make, String model, int year, int seats, String city,
                             String imageUrl, String operatorName, String operatorPhone, String driverName,
                             String conductorName, Instant submittedAt) {
    }

    /** @param minute minutes after midnight (null: some time that day); {@code time} shows it as "08:30" */
    public record StopView(LocalDate day, Integer minute, String time, String place, Double latitude, Double longitude,
                           String note, boolean overnight) {
        static StopView of(TripStop stop) {
            return new StopView(stop.getDay(), stop.getMinute(), stop.getMinute() == null ? null : RentalViews.clock(stop.getMinute()),
                    stop.getPlace(), stop.getLatitude(), stop.getLongitude(), stop.getNote(), stop.isOvernight());
        }
    }

    /** A trip: the traveller's own, or an operator's view of one they were asked about. */
    public record TripView(UUID id, String title, TripPurpose purpose, int groupSize, LocalDate startsOn, LocalDate endsOn,
                           int days, String pickupPlace, double pickupLatitude, double pickupLongitude, String notes,
                           int distanceKm, List<StopView> stops, boolean cancelled, String travellerName, long version) {
        static TripView of(Trip trip) {
            return new TripView(trip.getId(), trip.getTitle(), trip.getPurpose(), trip.getGroupSize(), trip.getStartsOn(),
                    trip.getEndsOn(), trip.days(), trip.getPickupPlace(), trip.getPickupLatitude(), trip.getPickupLongitude(),
                    trip.getNotes(), trip.getDistanceKm(), trip.getStops().stream().map(StopView::of).toList(),
                    trip.isCancelled(), trip.getTravellerName(), trip.getVersion());
        }
    }

    /** One of the traveller's trips in their list, with where its bus stands. */
    public record TripSummary(UUID id, String title, TripPurpose purpose, int groupSize, LocalDate startsOn, LocalDate endsOn,
                              int distanceKm, boolean cancelled, String busStatus, String confirmedBus, long quotes) {
    }

    /** A request for a bus, for the traveller or the operator. */
    public record RequestView(UUID id, UUID tripId, String tripTitle, UUID busId, String busName, String busSlug,
                              String busImageUrl, String operatorName, String operatorPhone, String travellerName,
                              String travellerPhone, LocalDate startsOn, LocalDate endsOn, int groupSize, int distanceKm,
                              String message, TripRequest.Status status, BigDecimal quoteAmount, String quoteNote,
                              String ownerMessage, BigDecimal suggestedPrice, boolean reviewable, UUID reviewId,
                              Instant createdAt) {
    }

    /** A request with its trip's whole schedule: what the operator quotes on. */
    public record RequestDetail(RequestView request, TripView trip) {
    }

    /** The traveller's trip with every bus they asked, oldest request first. */
    public record TripDetail(TripView trip, List<RequestView> requests) {
    }

    static ReviewView review(TripReview review, String busName, UUID viewerId) {
        return new ReviewView(review.getId(), review.getAuthorName(), review.getRating(), review.getComment(),
                review.getReply(), review.getRepliedAt(), review.getCreatedAt(), busName, review.getAuthorId().equals(viewerId));
    }
}
