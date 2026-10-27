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
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.marketwave.rental.domain.Checks.blank;
import static com.marketwave.rental.domain.Checks.blankToNull;
import static com.marketwave.rental.domain.Checks.text;

/**
 * A vehicle for rent. The owner fills it in; an admin approves it once, and from then on the
 * owner's edits show straight away. Its rates decide the price of each request, and its
 * accepted bookings and blocked days decide when it is free.
 */
@Entity
@Table(name = "rental_vehicles")
public class RentalVehicle extends BaseEntity {

    /** Rentals are in Sri Lanka: days, pickup and return times are Sri Lanka time. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    /** How far ahead renters can ask. */
    public static final int BOOKING_DAYS = 180;
    public static final int MAX_PHOTOS = 12;
    public static final int MAX_FEATURES = 30;
    private static final BigDecimal MAX_PRICE = new BigDecimal("10000000");

    public record Profile(String title, VehicleCategory category, String make, String model, int year,
                          Transmission transmission, Fuel fuel, int seats, Integer luggage, boolean airConditioned,
                          List<String> features, List<String> photos, String description, String city, double latitude,
                          double longitude, BigDecimal dailyRate, BigDecimal weeklyRate, Integer kmPerDay,
                          BigDecimal extraKmRate, BigDecimal deposit, DriverOption driverOption,
                          BigDecimal driverDailyRate, Integer minAge, Integer licenceYears, String rules, int minDays,
                          int maxDays) {

        public Profile {
            features = features == null ? List.of() : features.stream().filter(feature -> !blank(feature)).map(String::strip).toList();
            photos = photos == null ? List.of() : List.copyOf(photos);
        }

        /** @throws com.marketwave.commons.core.error.BadRequestException INVALID_VEHICLE, listing every problem */
        public Profile validated(int thisYear) {
            boolean driver = driverOption == DriverOption.WITH_DRIVER || driverOption == DriverOption.EITHER;
            new Checks("INVALID_VEHICLE", "vehicle")
                    .check(text(title).length() >= 3 && text(title).length() <= 100, "title: 3 to 100 characters")
                    .check(category != null, "category: choose the kind of vehicle")
                    .check(text(make).length() >= 1 && text(make).length() <= 40, "make: 1 to 40 characters")
                    .check(text(model).length() >= 1 && text(model).length() <= 60, "model: 1 to 60 characters")
                    .check(year >= 1950 && year <= thisYear + 1, "year: from 1950 to next year")
                    .check(transmission != null, "transmission: automatic or manual")
                    .check(fuel != null, "fuel: petrol, diesel, hybrid or electric")
                    .check(seats >= 1 && seats <= 80, "seats: 1 to 80")
                    .check(luggage == null || (luggage >= 0 && luggage <= 50), "luggage: 0 to 50 bags, or empty")
                    .check(features.size() <= MAX_FEATURES, "features: at most " + MAX_FEATURES)
                    .check(features.stream().allMatch(feature -> feature.length() <= 60), "features: at most 60 characters each")
                    .check(photos.size() <= MAX_PHOTOS, "photos: at most " + MAX_PHOTOS)
                    .check(photos.stream().allMatch(url -> url != null && Checks.URL.matcher(url).matches()), "photos: uploaded images only")
                    .check(text(description).length() <= 3000, "description: at most 3000 characters")
                    .check(text(city).length() >= 2 && text(city).length() <= 80, "city: 2 to 80 characters")
                    .check(Checks.inSriLanka(latitude, longitude), "location: put the pin where renters collect it, in Sri Lanka")
                    .check(price(dailyRate, true), "dailyRate: from Rs 100 to Rs 10,000,000")
                    .check(price(weeklyRate, false), "weeklyRate: from Rs 100 to Rs 10,000,000, or empty")
                    .check(kmPerDay == null || (kmPerDay >= 10 && kmPerDay <= 2000), "kmPerDay: 10 to 2000, or empty for no limit")
                    .check(extraKmRate == null || (extraKmRate.signum() >= 0 && extraKmRate.compareTo(MAX_PRICE) <= 0),
                            "extraKmRate: from 0, or empty")
                    .check(deposit == null || (deposit.signum() >= 0 && deposit.compareTo(MAX_PRICE) <= 0), "deposit: from 0, or empty")
                    .check(driverOption != null, "driverOption: self-drive, with a driver, or either")
                    .check(!driver || price(driverDailyRate, true), "driverDailyRate: the driver's price per day")
                    .check(minAge == null || (minAge >= 16 && minAge <= 80), "minAge: 16 to 80, or empty")
                    .check(licenceYears == null || (licenceYears >= 0 && licenceYears <= 50), "licenceYears: 0 to 50, or empty")
                    .check(text(rules).length() <= 1000, "rules: at most 1000 characters")
                    .check(minDays >= 1 && minDays <= 60, "minDays: 1 to 60")
                    .check(maxDays >= minDays && maxDays <= 365, "maxDays: from the minimum to 365")
                    .done();
            return this;
        }

        private static boolean price(BigDecimal amount, boolean required) {
            if (amount == null) {
                return !required;
            }
            return amount.compareTo(BigDecimal.valueOf(100)) >= 0 && amount.compareTo(MAX_PRICE) <= 0;
        }
    }

    /**
     * The price of a request: days times the rate (full weeks at the weekly rate, the days after
     * them never more than a week), plus the driver's days. The deposit is paid to the owner and
     * returned; it isn't part of the total.
     */
    public record Quote(int days, BigDecimal vehicleAmount, BigDecimal driverAmount, BigDecimal total, BigDecimal deposit) {
    }

    @Column(name = "host_id", nullable = false, updatable = false)
    private UUID hostId;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "title", nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false)
    private VehicleCategory category;

    @Column(name = "make", nullable = false)
    private String make;

    @Column(name = "model", nullable = false)
    private String model;

    @Column(name = "year", nullable = false)
    private int year;

    @Enumerated(EnumType.STRING)
    @Column(name = "transmission", nullable = false)
    private Transmission transmission;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel", nullable = false)
    private Fuel fuel;

    @Column(name = "seats", nullable = false)
    private int seats;

    @Column(name = "luggage")
    private Integer luggage;

    @Column(name = "air_conditioned", nullable = false)
    private boolean airConditioned;

    @Column(name = "description")
    private String description;

    @Column(name = "city", nullable = false)
    private String city;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "daily_rate", nullable = false)
    private BigDecimal dailyRate;

    @Column(name = "weekly_rate")
    private BigDecimal weeklyRate;

    @Column(name = "km_per_day")
    private Integer kmPerDay;

    @Column(name = "extra_km_rate")
    private BigDecimal extraKmRate;

    @Column(name = "deposit")
    private BigDecimal deposit;

    @Enumerated(EnumType.STRING)
    @Column(name = "driver_option", nullable = false)
    private DriverOption driverOption;

    @Column(name = "driver_daily_rate")
    private BigDecimal driverDailyRate;

    @Column(name = "min_age")
    private Integer minAge;

    @Column(name = "licence_years")
    private Integer licenceYears;

    @Column(name = "rules")
    private String rules;

    @Column(name = "min_days", nullable = false)
    private int minDays;

    @Column(name = "max_days", nullable = false)
    private int maxDays;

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
    @CollectionTable(name = "rental_vehicle_features", joinColumns = @JoinColumn(name = "vehicle_id"))
    @OrderColumn(name = "position")
    @Column(name = "feature", nullable = false)
    private List<String> features = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "rental_vehicle_photos", joinColumns = @JoinColumn(name = "vehicle_id"))
    @OrderColumn(name = "position")
    @Column(name = "url", nullable = false)
    private List<String> photos = new ArrayList<>();

    protected RentalVehicle() {
    }

    /** A new vehicle, waiting for an admin's approval. */
    public RentalVehicle(Host host, String slugBase, Profile profile, Instant now) {
        super(UuidV7.generate());
        this.hostId = host.getId();
        this.ownerId = host.getUserId();
        this.slug = slugBase + "-" + getId().toString().substring(30);
        apply(profile, now);
        this.status = VehicleStatus.PENDING;
        this.submittedAt = now;
    }

    /** The owner's edit. An approved vehicle stays approved: edits show straight away. */
    public void update(Profile profile, Instant now) {
        apply(profile, now);
    }

    private void apply(Profile profile, Instant now) {
        Profile valid = profile.validated(now.atZone(ZONE).getYear());
        this.title = valid.title().strip();
        this.category = valid.category();
        this.make = valid.make().strip();
        this.model = valid.model().strip();
        this.year = valid.year();
        this.transmission = valid.transmission();
        this.fuel = valid.fuel();
        this.seats = valid.seats();
        this.luggage = valid.luggage();
        this.airConditioned = valid.airConditioned();
        this.features = new ArrayList<>(valid.features());
        this.photos = new ArrayList<>(valid.photos());
        this.description = blankToNull(valid.description());
        this.city = valid.city().strip();
        this.latitude = valid.latitude();
        this.longitude = valid.longitude();
        this.dailyRate = valid.dailyRate();
        this.weeklyRate = valid.weeklyRate();
        this.kmPerDay = valid.kmPerDay();
        this.extraKmRate = valid.extraKmRate();
        this.deposit = valid.deposit();
        this.driverOption = valid.driverOption();
        this.driverDailyRate = valid.driverOption() == DriverOption.SELF_DRIVE ? null : valid.driverDailyRate();
        this.minAge = valid.minAge();
        this.licenceYears = valid.licenceYears();
        this.rules = blankToNull(valid.rules());
        this.minDays = valid.minDays();
        this.maxDays = valid.maxDays();
    }

    // ── Moderation and the owner's switch ───────────────────────────────────────────────

    public void approve(Instant now) {
        require(status == VehicleStatus.PENDING, "NOT_PENDING", "Only a vehicle waiting for review can be approved");
        status = VehicleStatus.APPROVED;
        statusReason = null;
        approvedAt = now;
    }

    public void reject(String reason) {
        require(status == VehicleStatus.PENDING, "NOT_PENDING", "Only a vehicle waiting for review can be turned down");
        status = VehicleStatus.REJECTED;
        statusReason = requireReason(reason);
    }

    /** After a rejection: the owner fixed it and asks again. */
    public void resubmit(Instant now) {
        require(status == VehicleStatus.REJECTED, "NOT_REJECTED", "Only a turned-down vehicle can be sent again");
        status = VehicleStatus.PENDING;
        submittedAt = now;
    }

    public void suspend(String reason) {
        require(status == VehicleStatus.APPROVED || status == VehicleStatus.PAUSED, "NOT_LIVE",
                "Only an approved vehicle can be taken down");
        status = VehicleStatus.SUSPENDED;
        statusReason = requireReason(reason);
    }

    public void reinstate() {
        require(status == VehicleStatus.SUSPENDED, "NOT_SUSPENDED", "Only a taken-down vehicle can go back up");
        status = VehicleStatus.APPROVED;
        statusReason = null;
    }

    /** The owner takes it off the search for a while; accepted bookings stand. */
    public void pause() {
        require(status == VehicleStatus.APPROVED, "NOT_APPROVED", "Only a vehicle on the search can be paused");
        status = VehicleStatus.PAUSED;
    }

    public void resume() {
        require(status == VehicleStatus.PAUSED, "NOT_PAUSED", "This vehicle isn't paused");
        status = VehicleStatus.APPROVED;
    }

    /** Anyone can find and ask for it. */
    public boolean isVisible() {
        return status == VehicleStatus.APPROVED;
    }

    public boolean isOwnedBy(UUID userId) {
        return ownerId.equals(userId);
    }

    // ── Prices and requests ─────────────────────────────────────────────────────────────

    /** Rental days: return day minus pickup day, and a same-day rental is one day. */
    public static int daysBetween(LocalDate from, LocalDate to) {
        return (int) Math.max(1, ChronoUnit.DAYS.between(from, to));
    }

    public Quote quote(LocalDate from, LocalDate to, boolean withDriver) {
        int days = daysBetween(from, to);
        BigDecimal vehicle;
        if (weeklyRate == null) {
            vehicle = dailyRate.multiply(BigDecimal.valueOf(days));
        } else {
            BigDecimal rest = dailyRate.multiply(BigDecimal.valueOf(days % 7));
            vehicle = weeklyRate.multiply(BigDecimal.valueOf(days / 7)).add(rest.min(weeklyRate));
        }
        BigDecimal driver = withDriver && driverDailyRate != null
                ? driverDailyRate.multiply(BigDecimal.valueOf(days)) : BigDecimal.ZERO;
        vehicle = vehicle.setScale(2, RoundingMode.HALF_UP);
        driver = driver.setScale(2, RoundingMode.HALF_UP);
        return new Quote(days, vehicle, driver, vehicle.add(driver), deposit);
    }

    /**
     * Whether a renter may ask for these days: the vehicle is on the search, the days are ahead
     * (today at the earliest) and within the owner's minimum and maximum, and the driver option is
     * one the owner offers.
     */
    public void checkRequest(LocalDate from, LocalDate to, boolean withDriver, LocalDate today) {
        require(isVisible(), "NOT_AVAILABLE", "This vehicle isn't taking requests");
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessRuleException("INVALID_DATES", "The return day must be on or after the pickup day");
        }
        if (from.isBefore(today) || from.isAfter(today.plusDays(BOOKING_DAYS))) {
            throw new BusinessRuleException("INVALID_DATES", "Pick up from today to " + BOOKING_DAYS + " days ahead");
        }
        int days = daysBetween(from, to);
        if (days < minDays || days > maxDays) {
            throw new BusinessRuleException("INVALID_DAYS",
                    minDays == maxDays ? "This vehicle is rented for " + minDays + " days"
                            : "This vehicle is rented for " + minDays + " to " + maxDays + " days");
        }
        if (!driverOption.allows(withDriver)) {
            throw new BusinessRuleException("DRIVER_OPTION", driverOption == DriverOption.WITH_DRIVER
                    ? "This vehicle comes with the owner's driver" : "This vehicle is rented without a driver");
        }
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
            throw new BusinessRuleException("REASON_REQUIRED", "Give the owner a reason");
        }
        String text = reason.strip();
        return text.length() > 500 ? text.substring(0, 500) : text;
    }

    public UUID getHostId() { return hostId; }
    public UUID getOwnerId() { return ownerId; }
    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public VehicleCategory getCategory() { return category; }
    public String getMake() { return make; }
    public String getModel() { return model; }
    public int getYear() { return year; }
    public Transmission getTransmission() { return transmission; }
    public Fuel getFuel() { return fuel; }
    public int getSeats() { return seats; }
    public Integer getLuggage() { return luggage; }
    public boolean isAirConditioned() { return airConditioned; }
    public String getDescription() { return description; }
    public String getCity() { return city; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public BigDecimal getDailyRate() { return dailyRate; }
    public BigDecimal getWeeklyRate() { return weeklyRate; }
    public Integer getKmPerDay() { return kmPerDay; }
    public BigDecimal getExtraKmRate() { return extraKmRate; }
    public BigDecimal getDeposit() { return deposit; }
    public DriverOption getDriverOption() { return driverOption; }
    public BigDecimal getDriverDailyRate() { return driverDailyRate; }
    public Integer getMinAge() { return minAge; }
    public Integer getLicenceYears() { return licenceYears; }
    public String getRules() { return rules; }
    public int getMinDays() { return minDays; }
    public int getMaxDays() { return maxDays; }
    public VehicleStatus getStatus() { return status; }
    public String getStatusReason() { return statusReason; }
    public int getRatingCount() { return ratingCount; }
    public BigDecimal getRatingAverage() { return ratingAverage; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getApprovedAt() { return approvedAt; }
    public List<String> getFeatures() { return List.copyOf(features); }
    public List<String> getPhotos() { return List.copyOf(photos); }
}
