package com.marketwave.rental.application;

import com.marketwave.rental.domain.Block;
import com.marketwave.rental.domain.DriverOption;
import com.marketwave.rental.domain.Fuel;
import com.marketwave.rental.domain.Host;
import com.marketwave.rental.domain.HostKind;
import com.marketwave.rental.domain.RentalBooking;
import com.marketwave.rental.domain.RentalReview;
import com.marketwave.rental.domain.RentalVehicle;
import com.marketwave.rental.domain.Transmission;
import com.marketwave.rental.domain.VehicleCategory;
import com.marketwave.rental.domain.VehicleStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What rental-service's API returns. */
public final class RentalViews {

    private RentalViews() {
    }

    /** An owner as renters see them: on their page, and beside each of their vehicles. */
    public record HostView(UUID id, String slug, String name, HostKind kind, String about, String logoUrl, String coverUrl,
                           String phone, String whatsapp, String email, String city, double latitude, double longitude,
                           BigDecimal ratingAverage, int ratingCount, Instant memberSince) {
        static HostView of(Host host) {
            return new HostView(host.getId(), host.getSlug(), host.getName(), host.getKind(), host.getAbout(), host.getLogoUrl(),
                    host.getCoverUrl(), host.getPhone(), host.getWhatsapp(), host.getEmail(), host.getCity(), host.getLatitude(),
                    host.getLongitude(), host.getRatingAverage(), host.getRatingCount(), host.getCreatedAt());
        }
    }

    /** The owner's own profile, to edit. */
    public record OwnedHost(UUID id, String slug, String name, HostKind kind, String about, String logoUrl, String coverUrl,
                            String phone, String whatsapp, String email, String address, String city, double latitude,
                            double longitude, BigDecimal ratingAverage, int ratingCount, long version) {
        static OwnedHost of(Host host) {
            return new OwnedHost(host.getId(), host.getSlug(), host.getName(), host.getKind(), host.getAbout(), host.getLogoUrl(),
                    host.getCoverUrl(), host.getPhone(), host.getWhatsapp(), host.getEmail(), host.getAddress(), host.getCity(),
                    host.getLatitude(), host.getLongitude(), host.getRatingAverage(), host.getRatingCount(), host.getVersion());
        }
    }

    /** One owner in the directory. */
    public record HostCard(UUID id, String slug, String name, HostKind kind, String logoUrl, String coverUrl, String city,
                           BigDecimal ratingAverage, int ratingCount, long vehicles, long buses) {
    }

    public record HostDirectory(List<HostCard> items, int page, boolean hasMore) {
    }

    /** An owner's public page: who they are, their vehicles and trip buses, the latest reviews of both. */
    public record HostPage(HostView host, List<VehicleCard> vehicles, List<TripViews.BusCard> buses, List<ReviewView> reviews) {
    }

    /** A vehicle in search results, on the map and on its owner's page. */
    public record VehicleCard(UUID id, String slug, String title, VehicleCategory category, String make, String model, int year,
                              Transmission transmission, Fuel fuel, int seats, boolean airConditioned, String imageUrl,
                              String city, double latitude, double longitude, Double distanceKm, BigDecimal dailyRate,
                              DriverOption driverOption, BigDecimal driverDailyRate, BigDecimal ratingAverage, int ratingCount,
                              String hostName, String hostSlug) {
    }

    public record SearchResult(List<VehicleCard> items, int page, boolean hasMore) {
    }

    public record RatingView(BigDecimal average, int count, Map<Integer, Long> stars) {
    }

    /** A vehicle's public page. */
    public record VehicleDetail(UUID id, String slug, String title, VehicleCategory category, String make, String model,
                                int year, Transmission transmission, Fuel fuel, int seats, Integer luggage,
                                boolean airConditioned, List<String> features, List<String> photos, String description,
                                String city, double latitude, double longitude, BigDecimal dailyRate, BigDecimal weeklyRate,
                                Integer kmPerDay, BigDecimal extraKmRate, BigDecimal deposit, DriverOption driverOption,
                                BigDecimal driverDailyRate, Integer minAge, Integer licenceYears, String rules, int minDays,
                                int maxDays, VehicleStatus status, RatingView rating, HostView host, UUID ownerId) {
    }

    /** The owner's view of a vehicle: everything they can edit, and where it stands. */
    public record OwnedVehicle(UUID id, String slug, String title, VehicleCategory category, String make, String model,
                               int year, Transmission transmission, Fuel fuel, int seats, Integer luggage,
                               boolean airConditioned, List<String> features, List<String> photos, String description,
                               String city, double latitude, double longitude, BigDecimal dailyRate, BigDecimal weeklyRate,
                               Integer kmPerDay, BigDecimal extraKmRate, BigDecimal deposit, DriverOption driverOption,
                               BigDecimal driverDailyRate, Integer minAge, Integer licenceYears, String rules, int minDays,
                               int maxDays, VehicleStatus status, String statusReason, BigDecimal ratingAverage,
                               int ratingCount, Instant submittedAt, Instant approvedAt, long version) {
        static OwnedVehicle of(RentalVehicle v) {
            return new OwnedVehicle(v.getId(), v.getSlug(), v.getTitle(), v.getCategory(), v.getMake(), v.getModel(), v.getYear(),
                    v.getTransmission(), v.getFuel(), v.getSeats(), v.getLuggage(), v.isAirConditioned(), v.getFeatures(),
                    v.getPhotos(), v.getDescription(), v.getCity(), v.getLatitude(), v.getLongitude(), v.getDailyRate(),
                    v.getWeeklyRate(), v.getKmPerDay(), v.getExtraKmRate(), v.getDeposit(), v.getDriverOption(),
                    v.getDriverDailyRate(), v.getMinAge(), v.getLicenceYears(), v.getRules(), v.getMinDays(), v.getMaxDays(),
                    v.getStatus(), v.getStatusReason(), v.getRatingAverage(), v.getRatingCount(), v.getSubmittedAt(),
                    v.getApprovedAt(), v.getVersion());
        }
    }

    /** One of the owner's vehicles in their list. */
    public record VehicleSummary(UUID id, String slug, String title, VehicleCategory category, String imageUrl,
                                 BigDecimal dailyRate, VehicleStatus status, String statusReason, BigDecimal ratingAverage,
                                 int ratingCount, long waitingRequests) {
    }

    /** A vehicle as other services see it (chat names it in a conversation). */
    public record VehicleRef(UUID id, UUID ownerId, String title, String slug, String imageUrl, BigDecimal dailyRate,
                             String ownerName, boolean available) {
    }

    /** The price of some days, before asking. */
    public record QuoteView(LocalDate startsOn, LocalDate endsOn, boolean withDriver, int days, BigDecimal vehicleAmount,
                            BigDecimal driverAmount, BigDecimal total, BigDecimal deposit, Integer kmIncluded) {
        static QuoteView of(LocalDate from, LocalDate to, boolean withDriver, RentalVehicle.Quote quote, Integer kmPerDay) {
            return new QuoteView(from, to, withDriver, quote.days(), quote.vehicleAmount(), quote.driverAmount(),
                    quote.total(), quote.deposit(), kmPerDay == null ? null : kmPerDay * quote.days());
        }
    }

    /** Days the vehicle is taken: by an accepted booking or by the owner. Both days included. */
    public record BusyDays(LocalDate from, LocalDate to, String reason) {
    }

    public record BlockView(UUID id, LocalDate startsOn, LocalDate endsOn, String note) {
        static BlockView of(Block block) {
            return new BlockView(block.getId(), block.getStartsOn(), block.getEndsOn(), block.getNote());
        }
    }

    /** One booking, for its renter or the vehicle's owner. */
    public record BookingView(UUID id, UUID vehicleId, String vehicleTitle, String vehicleSlug, String vehicleImageUrl,
                              String hostName, String hostPhone, UUID ownerId, UUID renterId, String renterName,
                              String renterPhone, String renterEmail, LocalDate startsOn, LocalDate endsOn, String pickupTime,
                              String returnTime, boolean withDriver, String pickupPlace, String message, int days,
                              BigDecimal vehicleAmount, BigDecimal driverAmount, BigDecimal total, BigDecimal deposit,
                              RentalBooking.Status status, String ownerMessage, BigDecimal depositPaid,
                              String depositReference, LocalDate depositPaidOn, boolean reviewable, UUID reviewId,
                              Instant createdAt) {
    }

    /** @param mine the viewer wrote it */
    public record ReviewView(UUID id, String authorName, int rating, String comment, String reply, Instant repliedAt,
                             Instant createdAt, String vehicleTitle, boolean mine) {
        static ReviewView of(RentalReview review, String vehicleTitle, UUID viewerId) {
            return new ReviewView(review.getId(), review.getAuthorName(), review.getRating(), review.getComment(),
                    review.getReply(), review.getRepliedAt(), review.getCreatedAt(), vehicleTitle,
                    review.getAuthorId().equals(viewerId));
        }
    }

    public record ReviewPage(List<ReviewView> items, int page, boolean hasMore) {
    }

    /** A vehicle waiting for an admin, with what they need to judge it. */
    public record PendingVehicle(UUID id, String slug, String title, VehicleCategory category, String make, String model,
                                 int year, String city, String imageUrl, BigDecimal dailyRate, DriverOption driverOption,
                                 String hostName, String hostPhone, UUID ownerId, Instant submittedAt) {
    }

    /** A reported review; {@code subject} BUS means the title and slug are a trip bus's. */
    public record ReportView(UUID id, UUID reviewId, String vehicleTitle, String vehicleSlug, String authorName, int rating,
                             String comment, String reason, String note, Instant createdAt, String subject) {
    }

    /** "08:30" for a number of minutes after midnight. */
    static String clock(int minutes) {
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }
}
