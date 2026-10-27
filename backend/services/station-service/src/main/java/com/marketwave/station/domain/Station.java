package com.marketwave.station.domain;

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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A service, wash or EV charging station. The owner fills it in; an admin approves it once,
 * and from then on the owner's edits show straight away. Its hours, bays and slot length decide
 * when customers can book.
 */
@Entity
@Table(name = "stations")
public class Station extends BaseEntity {

    /** Stations are in Sri Lanka: hours, "open now" and booking times are Sri Lanka time. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    /** How far ahead customers can book. */
    public static final int BOOKING_DAYS = 60;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "whatsapp")
    private String whatsapp;

    @Column(name = "address", nullable = false)
    private String address;

    @Column(name = "city", nullable = false)
    private String city;

    @Column(name = "country", nullable = false)
    private String country;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(name = "cover_url")
    private String coverUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StationStatus status;

    @Column(name = "status_reason")
    private String statusReason;

    @Column(name = "bays", nullable = false)
    private int bays;

    @Column(name = "bookings_open", nullable = false)
    private boolean bookingsOpen;

    @Column(name = "slot_minutes", nullable = false)
    private int slotMinutes;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @Column(name = "rating_average")
    private BigDecimal ratingAverage;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @ElementCollection
    @CollectionTable(name = "station_types", joinColumns = @JoinColumn(name = "station_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private Set<StationType> types = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "station_services", joinColumns = @JoinColumn(name = "station_id"))
    @OrderColumn(name = "position")
    private List<ServiceItem> services = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "station_chargers", joinColumns = @JoinColumn(name = "station_id"))
    @OrderColumn(name = "position")
    private List<Charger> chargers = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "station_hours", joinColumns = @JoinColumn(name = "station_id"))
    private Set<OpeningHours> hours = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "station_photos", joinColumns = @JoinColumn(name = "station_id"))
    @OrderColumn(name = "position")
    @Column(name = "url", nullable = false)
    private List<String> photos = new ArrayList<>();

    protected Station() {
    }

    private Station(UUID ownerId, String slug) {
        super(UuidV7.generate());
        this.ownerId = ownerId;
        this.slug = slug;
        this.country = "LK";
    }

    /** A new station, waiting for an admin's approval. */
    public static Station create(UUID ownerId, String slugBase, StationProfile profile, Instant now) {
        Station station = new Station(ownerId, null);
        station.slug = slugBase + "-" + station.getId().toString().substring(30);
        station.apply(profile.validated());
        station.status = StationStatus.PENDING;
        station.submittedAt = now;
        return station;
    }

    /** The owner's edit. An approved station stays approved: edits show straight away. */
    public void update(StationProfile profile) {
        apply(profile.validated());
    }

    private void apply(StationProfile profile) {
        this.name = profile.name().strip();
        this.description = blankToNull(profile.description());
        this.types = new HashSet<>(profile.typeSet());
        this.phone = profile.phone().strip();
        this.whatsapp = blankToNull(profile.whatsapp());
        this.address = profile.address().strip();
        this.city = profile.city().strip();
        this.latitude = profile.latitude();
        this.longitude = profile.longitude();
        this.logoUrl = blankToNull(profile.logoUrl());
        this.coverUrl = blankToNull(profile.coverUrl());
        this.photos = new ArrayList<>(profile.photos());
        Map<String, ServiceItem> existing = services.stream().collect(Collectors.toMap(ServiceItem::getKey, Function.identity()));
        this.services = new ArrayList<>(profile.services().stream()
                .map(service -> new ServiceItem(
                        service.key() != null && existing.containsKey(service.key()) ? service.key() : newKey(),
                        service.name().strip(), blankToNull(service.description()), service.price(), service.minutes()))
                .toList());
        this.chargers = new ArrayList<>(profile.chargersToKeep().stream()
                .map(charger -> new Charger(charger.connector(), charger.powerKw(), charger.howMany())).toList());
        this.hours = new HashSet<>(profile.hours().stream()
                .map(day -> new OpeningHours(day.day(), day.opens(), day.closes())).toList());
        this.bays = profile.bays();
        this.bookingsOpen = profile.bookingsOpen();
        this.slotMinutes = profile.slotMinutes();
    }

    // ── Moderation ──────────────────────────────────────────────────────────────────────

    public void approve(Instant now) {
        require(status == StationStatus.PENDING, "NOT_PENDING", "Only a station waiting for review can be approved");
        status = StationStatus.APPROVED;
        statusReason = null;
        approvedAt = now;
    }

    public void reject(String reason) {
        require(status == StationStatus.PENDING, "NOT_PENDING", "Only a station waiting for review can be turned down");
        status = StationStatus.REJECTED;
        statusReason = requireReason(reason);
    }

    /** After a rejection: the owner fixed it and asks again. */
    public void resubmit(Instant now) {
        require(status == StationStatus.REJECTED, "NOT_REJECTED", "Only a turned-down station can be sent again");
        status = StationStatus.PENDING;
        submittedAt = now;
    }

    public void suspend(String reason) {
        require(status == StationStatus.APPROVED, "NOT_APPROVED", "Only a station on the map can be suspended");
        status = StationStatus.SUSPENDED;
        statusReason = requireReason(reason);
    }

    public void reinstate() {
        require(status == StationStatus.SUSPENDED, "NOT_SUSPENDED", "Only a suspended station can go back on the map");
        status = StationStatus.APPROVED;
        statusReason = null;
    }

    // ── Time ────────────────────────────────────────────────────────────────────────────

    public boolean isOpenAt(Instant at) {
        ZonedDateTime local = at.atZone(ZONE);
        return hours.stream().anyMatch(day -> day.covers(local.getDayOfWeek(), local.toLocalTime()));
    }

    /**
     * Booking times on a day: every slot from opening, ending by closing time, still ahead of
     * now and within {@link #BOOKING_DAYS} days.
     */
    public List<Instant> slotsOn(LocalDate date, Instant now) {
        LocalDate today = now.atZone(ZONE).toLocalDate();
        if (date.isBefore(today) || date.isAfter(today.plusDays(BOOKING_DAYS))) {
            return List.of();
        }
        DayOfWeek weekday = date.getDayOfWeek();
        List<Instant> slots = new ArrayList<>();
        for (OpeningHours day : hours) {
            if (day.getDay() != weekday) {
                continue;
            }
            int opens = day.getOpens().toSecondOfDay() / 60;
            int closes = day.getCloses().toSecondOfDay() / 60;
            for (int minute = opens; minute + slotMinutes <= closes; minute += slotMinutes) {
                Instant start = date.atTime(LocalTime.ofSecondOfDay(minute * 60L)).atZone(ZONE).toInstant();
                if (start.isAfter(now)) {
                    slots.add(start);
                }
            }
        }
        slots.sort(null);
        return slots;
    }

    /** Whether customers can book this time: an approved station taking bookings, on one of its slots. */
    public boolean takesBookingAt(Instant start, Instant now) {
        return status == StationStatus.APPROVED && bookingsOpen
                && slotsOn(start.atZone(ZONE).toLocalDate(), now).contains(start);
    }

    // ── Ratings ─────────────────────────────────────────────────────────────────────────

    /** The reviews' average and count, recounted after each change. */
    public void rated(double average, int count) {
        this.ratingCount = count;
        this.ratingAverage = count == 0 ? null : BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP);
    }

    // ── Read access ─────────────────────────────────────────────────────────────────────

    public boolean isVisible() {
        return status == StationStatus.APPROVED;
    }

    public boolean isOwnedBy(UUID userId) {
        return ownerId.equals(userId);
    }

    public Optional<ServiceItem> service(String key) {
        return services.stream().filter(service -> service.getKey().equals(key)).findFirst();
    }

    private static String newKey() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static void require(boolean ok, String code, String message) {
        if (!ok) {
            throw new BusinessRuleException(code, message);
        }
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.strip().length() > 500) {
            throw new BusinessRuleException("REASON_REQUIRED", "Say why, in up to 500 characters");
        }
        return reason.strip();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getOwnerId() { return ownerId; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getPhone() { return phone; }
    public String getWhatsapp() { return whatsapp; }
    public String getAddress() { return address; }
    public String getCity() { return city; }
    public String getCountry() { return country; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getLogoUrl() { return logoUrl; }
    public String getCoverUrl() { return coverUrl; }
    public StationStatus getStatus() { return status; }
    public String getStatusReason() { return statusReason; }
    public int getBays() { return bays; }
    public boolean isBookingsOpen() { return bookingsOpen; }
    public int getSlotMinutes() { return slotMinutes; }
    public int getRatingCount() { return ratingCount; }
    public BigDecimal getRatingAverage() { return ratingAverage; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getApprovedAt() { return approvedAt; }
    public Set<StationType> getTypes() { return types.isEmpty() ? EnumSet.noneOf(StationType.class) : EnumSet.copyOf(types); }
    public List<ServiceItem> getServices() { return List.copyOf(services); }
    public List<Charger> getChargers() { return List.copyOf(chargers); }
    public List<OpeningHours> getHours() {
        return hours.stream().sorted((a, b) -> a.getDay().compareTo(b.getDay())).toList();
    }
    public List<String> getPhotos() { return List.copyOf(photos); }
}
