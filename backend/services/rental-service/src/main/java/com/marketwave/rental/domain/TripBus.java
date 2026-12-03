package com.marketwave.rental.domain;

import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.marketwave.rental.domain.Checks.blank;
import static com.marketwave.rental.domain.Checks.blankToNull;
import static com.marketwave.rental.domain.Checks.text;

/**
 * A bus for trips: it always comes with its driver and conductor. Like a rental vehicle, an admin
 * approves it once. Its rates suggest a price for each trip; the operator quotes the real one.
 */
@Entity
@Table(name = "trip_buses")
public class TripBus extends BaseEntity {

    public static final Set<String> LAYOUTS = Set.of("2x1", "2x2", "2x3");
    private static final BigDecimal MAX_PRICE = new BigDecimal("10000000");

    /**
     * @param perKmRate     the price of a kilometre
     * @param minKmPerDay   kilometres charged each day at least (a short day still uses the bus)
     * @param crewAllowance the driver's and conductor's allowance ("bata") for each day
     */
    public record Profile(String name, String make, String model, int year, int seats, String layout, Set<Amenity> amenities,
                          List<String> photos, String description, String insurance, String routePermit,
                          LocalDate lastServiceOn, String city, double latitude, double longitude, BigDecimal perKmRate,
                          int minKmPerDay, BigDecimal crewAllowance, String overnightNote, UUID driverId, UUID conductorId) {

        public Profile {
            amenities = amenities == null ? Set.of() : Set.copyOf(amenities);
            photos = photos == null ? List.of() : List.copyOf(photos);
        }

        /** @throws com.marketwave.commons.core.error.BadRequestException INVALID_BUS, listing every problem */
        public Profile validated(int thisYear, LocalDate today) {
            new Checks("INVALID_BUS", "bus")
                    .check(text(name).length() >= 3 && text(name).length() <= 100, "name: 3 to 100 characters")
                    .check(text(make).length() >= 1 && text(make).length() <= 40, "make: 1 to 40 characters")
                    .check(text(model).length() >= 1 && text(model).length() <= 60, "model: 1 to 60 characters")
                    .check(year >= 1970 && year <= thisYear + 1, "year: from 1970 to next year")
                    .check(seats >= 10 && seats <= 80, "seats: 10 to 80")
                    .check(layout != null && LAYOUTS.contains(layout), "layout: 2x1, 2x2 or 2x3")
                    .check(photos.size() <= RentalVehicle.MAX_PHOTOS, "photos: at most " + RentalVehicle.MAX_PHOTOS)
                    .check(photos.stream().allMatch(url -> url != null && Checks.URL.matcher(url).matches()), "photos: uploaded images only")
                    .check(text(description).length() <= 3000, "description: at most 3000 characters")
                    .check(text(insurance).length() <= 200, "insurance: at most 200 characters")
                    .check(text(routePermit).length() <= 200, "routePermit: at most 200 characters")
                    .check(lastServiceOn == null || !lastServiceOn.isAfter(today), "lastServiceOn: a day that has passed")
                    .check(text(city).length() >= 2 && text(city).length() <= 80, "city: 2 to 80 characters")
                    .check(Checks.inSriLanka(latitude, longitude), "location: put the pin where the bus is kept, in Sri Lanka")
                    .check(perKmRate != null && perKmRate.signum() > 0 && perKmRate.compareTo(MAX_PRICE) <= 0, "perKmRate: the price of a kilometre")
                    .check(minKmPerDay >= 0 && minKmPerDay <= 1000, "minKmPerDay: 0 to 1000")
                    .check(crewAllowance != null && crewAllowance.signum() >= 0 && crewAllowance.compareTo(MAX_PRICE) <= 0,
                            "crewAllowance: the crew's allowance for a day, or 0")
                    .check(text(overnightNote).length() <= 300, "overnightNote: at most 300 characters")
                    .check(driverId != null, "driverId: choose the bus's driver")
                    .check(conductorId != null, "conductorId: choose the bus's conductor")
                    .done();
            return this;
        }
    }

    @Column(name = "host_id", nullable = false, updatable = false)
    private UUID hostId;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "make", nullable = false)
    private String make;

    @Column(name = "model", nullable = false)
    private String model;

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "seats", nullable = false)
    private int seats;

    @Column(name = "layout", nullable = false)
    private String layout;

    @Column(name = "description")
    private String description;

    @Column(name = "insurance")
    private String insurance;

    @Column(name = "route_permit")
    private String routePermit;

    @Column(name = "last_service_on")
    private LocalDate lastServiceOn;

    @Column(name = "city", nullable = false)
    private String city;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "per_km_rate", nullable = false)
    private BigDecimal perKmRate;

    @Column(name = "min_km_per_day", nullable = false)
    private int minKmPerDay;

    @Column(name = "crew_allowance", nullable = false)
    private BigDecimal crewAllowance;

    @Column(name = "overnight_note")
    private String overnightNote;

    @Column(name = "driver_id", nullable = false)
    private UUID driverId;

    @Column(name = "conductor_id", nullable = false)
    private UUID conductorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private VehicleStatus status;

    @Column(name = "status_reason")
    private String statusReason;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @Column(name = "rating_average")
    private BigDecimal ratingAverage;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @ElementCollection
    @CollectionTable(name = "trip_bus_amenities", joinColumns = @JoinColumn(name = "bus_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "amenity", nullable = false)
    private Set<Amenity> amenities = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "trip_bus_photos", joinColumns = @JoinColumn(name = "bus_id"))
    @OrderColumn(name = "position")
    @Column(name = "url", nullable = false)
    private List<String> photos = new ArrayList<>();

    protected TripBus() {
    }

    /** A new bus, waiting for an admin. Its driver and conductor are the operator's own crew. */
    public TripBus(Host host, String slugBase, Profile profile, CrewMember driver, CrewMember conductor, Instant now) {
        super(UuidV7.generate());
        this.hostId = host.getId();
        this.ownerId = host.getUserId();
        this.slug = slugBase + "-" + getId().toString().substring(30);
        apply(profile, driver, conductor, now);
        this.status = VehicleStatus.PENDING;
        this.submittedAt = now;
    }

    public void update(Profile profile, CrewMember driver, CrewMember conductor, Instant now) {
        apply(profile, driver, conductor, now);
    }

    private void apply(Profile profile, CrewMember driver, CrewMember conductor, Instant now) {
        Profile valid = profile.validated(now.atZone(RentalVehicle.ZONE).getYear(), now.atZone(RentalVehicle.ZONE).toLocalDate());
        if (!driver.getHostId().equals(hostId) || driver.getRole() != CrewRole.DRIVER) {
            throw new BusinessRuleException("INVALID_CREW", "Choose one of your drivers");
        }
        if (!conductor.getHostId().equals(hostId) || conductor.getRole() != CrewRole.CONDUCTOR) {
            throw new BusinessRuleException("INVALID_CREW", "Choose one of your conductors");
        }
        this.name = valid.name().strip();
        this.make = valid.make().strip();
        this.model = valid.model().strip();
        this.year = valid.year();
        this.seats = valid.seats();
        this.layout = valid.layout();
        this.amenities = valid.amenities().isEmpty() ? new HashSet<>() : EnumSet.copyOf(valid.amenities());
        this.photos = new ArrayList<>(valid.photos());
        this.description = blankToNull(valid.description());
        this.insurance = blankToNull(valid.insurance());
        this.routePermit = blankToNull(valid.routePermit());
        this.lastServiceOn = valid.lastServiceOn();
        this.city = valid.city().strip();
        this.latitude = valid.latitude();
        this.longitude = valid.longitude();
        this.perKmRate = valid.perKmRate();
        this.minKmPerDay = valid.minKmPerDay();
        this.crewAllowance = valid.crewAllowance();
        this.overnightNote = blankToNull(valid.overnightNote());
        this.driverId = driver.getId();
        this.conductorId = conductor.getId();
    }

    /**
     * What the operator's rates come to for a trip: the kilometres (at least the daily minimum on
     * each day) at the per-km rate, plus the crew's allowance for each day. A starting point: the
     * operator quotes the real price.
     */
    public BigDecimal suggestedPrice(int days, int distanceKm) {
        int kilometres = Math.max(distanceKm, minKmPerDay * days);
        return perKmRate.multiply(BigDecimal.valueOf(kilometres))
                .add(crewAllowance.multiply(BigDecimal.valueOf(days)))
                .setScale(0, RoundingMode.HALF_UP);
    }

    // ── Moderation and the operator's switch (as for rental vehicles) ───────────────────

    public void approve(Instant now) {
        require(status == VehicleStatus.PENDING, "NOT_PENDING", "Only a bus waiting for review can be approved");
        status = VehicleStatus.APPROVED;
        statusReason = null;
        approvedAt = now;
    }

    public void reject(String reason) {
        require(status == VehicleStatus.PENDING, "NOT_PENDING", "Only a bus waiting for review can be turned down");
        status = VehicleStatus.REJECTED;
        statusReason = requireReason(reason);
    }

    public void resubmit(Instant now) {
        require(status == VehicleStatus.REJECTED, "NOT_REJECTED", "Only a turned-down bus can be sent again");
        status = VehicleStatus.PENDING;
        submittedAt = now;
    }

    public void suspend(String reason) {
        require(status == VehicleStatus.APPROVED || status == VehicleStatus.PAUSED, "NOT_LIVE", "Only an approved bus can be taken down");
        status = VehicleStatus.SUSPENDED;
        statusReason = requireReason(reason);
    }

    /** A moderator puts a taken-down bus back. */
    public void reinstate() {
        require(status == VehicleStatus.SUSPENDED, "NOT_SUSPENDED", "Only a taken-down bus can be put back");
        status = VehicleStatus.APPROVED;
        statusReason = null;
    }

    public void pause() {
        require(status == VehicleStatus.APPROVED, "NOT_APPROVED", "Only a bus taking trips can be paused");
        status = VehicleStatus.PAUSED;
    }

    public void resume() {
        require(status == VehicleStatus.PAUSED, "NOT_PAUSED", "This bus isn't paused");
        status = VehicleStatus.APPROVED;
    }

    public boolean isVisible() {
        return status == VehicleStatus.APPROVED;
    }

    public boolean isOwnedBy(UUID userId) {
        return ownerId.equals(userId);
    }

    public void rated(double average, int count) {
        ratingCount = count;
        ratingAverage = count == 0 ? null : BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP);
    }

    private static void require(boolean ok, String code, String message) {
        if (!ok) {
            throw new BusinessRuleException(code, message);
        }
    }

    private static String requireReason(String reason) {
        if (blank(reason)) {
            throw new BusinessRuleException("REASON_REQUIRED", "Give the operator a reason");
        }
        String text = reason.strip();
        return text.length() > 500 ? text.substring(0, 500) : text;
    }

    public UUID getHostId() { return hostId; }
    public UUID getOwnerId() { return ownerId; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getMake() { return make; }
    public String getModel() { return model; }
    public int getYear() { return year; }
    public int getSeats() { return seats; }
    public String getLayout() { return layout; }
    public String getDescription() { return description; }
    public String getInsurance() { return insurance; }
    public String getRoutePermit() { return routePermit; }
    public LocalDate getLastServiceOn() { return lastServiceOn; }
    public String getCity() { return city; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public BigDecimal getPerKmRate() { return perKmRate; }
    public int getMinKmPerDay() { return minKmPerDay; }
    public BigDecimal getCrewAllowance() { return crewAllowance; }
    public String getOvernightNote() { return overnightNote; }
    public UUID getDriverId() { return driverId; }
    public UUID getConductorId() { return conductorId; }
    public VehicleStatus getStatus() { return status; }
    public String getStatusReason() { return statusReason; }
    public int getRatingCount() { return ratingCount; }
    public BigDecimal getRatingAverage() { return ratingAverage; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getApprovedAt() { return approvedAt; }
    public Set<Amenity> getAmenities() { return Set.copyOf(amenities); }
    public List<String> getPhotos() { return List.copyOf(photos); }
}
