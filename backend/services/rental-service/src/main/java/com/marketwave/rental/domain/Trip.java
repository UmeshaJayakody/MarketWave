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

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static com.marketwave.rental.domain.Checks.blankToNull;
import static com.marketwave.rental.domain.Checks.text;

/**
 * A traveller's trip, private to them: who's going, when, where they're picked up, and the
 * schedule day by day. Its distance, worked out from the stops, is what operators quote on.
 */
@Entity
@Table(name = "trips")
public class Trip extends BaseEntity {

    public static final int MAX_DAYS = 30;
    public static final int MAX_STOPS = 60;
    /** Roads wind: the straight line between stops times this is about the road distance. */
    static final double ROAD_FACTOR = 1.3;

    public record Stop(LocalDate day, Integer minute, String place, Double latitude, Double longitude, String note, boolean overnight) {
    }

    public record Plan(String title, TripPurpose purpose, int groupSize, LocalDate startsOn, LocalDate endsOn, String pickupPlace,
                       double pickupLatitude, double pickupLongitude, String notes, List<Stop> stops) {

        public Plan {
            stops = stops == null ? List.of() : List.copyOf(stops);
        }

        /** @throws com.marketwave.commons.core.error.BadRequestException INVALID_TRIP, listing every problem */
        public Plan validated(LocalDate today) {
            Checks checks = new Checks("INVALID_TRIP", "trip")
                    .check(text(title).length() >= 3 && text(title).length() <= 100, "title: 3 to 100 characters")
                    .check(purpose != null, "purpose: what the trip is for")
                    .check(groupSize >= 1 && groupSize <= 80, "groupSize: 1 to 80 people")
                    .check(startsOn != null && !startsOn.isBefore(today), "startsOn: today or later")
                    .check(startsOn != null && endsOn != null && !endsOn.isBefore(startsOn), "endsOn: on or after the first day")
                    .check(startsOn == null || endsOn == null || ChronoUnit.DAYS.between(startsOn, endsOn) < MAX_DAYS,
                            "endsOn: a trip is at most " + MAX_DAYS + " days")
                    .check(text(pickupPlace).length() >= 2 && text(pickupPlace).length() <= 200, "pickupPlace: where the bus picks you up")
                    .check(Checks.inSriLanka(pickupLatitude, pickupLongitude), "pickup: put the pin where the bus picks you up, in Sri Lanka")
                    .check(text(notes).length() <= 1000, "notes: at most 1000 characters")
                    .check(stops.size() <= MAX_STOPS, "stops: at most " + MAX_STOPS);
            for (int i = 0; i < stops.size(); i++) {
                Stop stop = stops.get(i);
                checks.check(stop.day() != null && startsOn != null && endsOn != null
                                && !stop.day().isBefore(startsOn) && !stop.day().isAfter(endsOn),
                        "stops[" + i + "].day: a day of the trip")
                        .check(text(stop.place()).length() >= 1 && text(stop.place()).length() <= 120, "stops[" + i + "].place: where you stop")
                        .check(stop.minute() == null || (stop.minute() >= 0 && stop.minute() <= 1439), "stops[" + i + "].minute: a time of day")
                        .check((stop.latitude() == null) == (stop.longitude() == null)
                                        && (stop.latitude() == null || Checks.inSriLanka(stop.latitude(), stop.longitude())),
                                "stops[" + i + "]: a place in Sri Lanka")
                        .check(text(stop.note()).length() <= 300, "stops[" + i + "].note: at most 300 characters");
            }
            checks.done();
            return this;
        }
    }

    @Column(name = "traveller_id", nullable = false, updatable = false)
    private UUID travellerId;

    @Column(name = "traveller_name", nullable = false)
    private String travellerName;

    @Column(name = "title", nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false)
    private TripPurpose purpose;

    @Column(name = "group_size", nullable = false)
    private int groupSize;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(name = "pickup_place", nullable = false)
    private String pickupPlace;

    @Column(name = "pickup_latitude", nullable = false)
    private double pickupLatitude;

    @Column(name = "pickup_longitude", nullable = false)
    private double pickupLongitude;

    @Column(name = "notes")
    private String notes;

    @Column(name = "distance_km", nullable = false)
    private int distanceKm;

    @Column(name = "cancelled", nullable = false)
    private boolean cancelled;

    @ElementCollection
    @CollectionTable(name = "trip_stops", joinColumns = @JoinColumn(name = "trip_id"))
    @OrderColumn(name = "position")
    private List<TripStop> stops = new ArrayList<>();

    protected Trip() {
    }

    public Trip(UUID travellerId, String travellerName, Plan plan, LocalDate today) {
        super(UuidV7.generate());
        this.travellerId = travellerId;
        this.travellerName = Checks.blank(travellerName) ? "Traveller" : travellerName.strip();
        apply(plan, today);
    }

    /**
     * The traveller's change. Once a bus is confirmed the dates and the group are fixed (the bus
     * is booked for them); the schedule within those days can still change.
     */
    public void update(Plan plan, LocalDate today, boolean busConfirmed) {
        if (cancelled) {
            throw new BusinessRuleException("TRIP_CANCELLED", "This trip was cancelled");
        }
        if (busConfirmed && (!plan.startsOn().equals(startsOn) || !plan.endsOn().equals(endsOn) || plan.groupSize() > groupSize)) {
            throw new BusinessRuleException("TRIP_BOOKED",
                    "A bus is confirmed for these days and this group. Talk to the operator before changing them.");
        }
        apply(plan, today);
    }

    private void apply(Plan plan, LocalDate today) {
        Plan valid = plan.validated(today);
        this.title = valid.title().strip();
        this.purpose = valid.purpose();
        this.groupSize = valid.groupSize();
        this.startsOn = valid.startsOn();
        this.endsOn = valid.endsOn();
        this.pickupPlace = valid.pickupPlace().strip();
        this.pickupLatitude = valid.pickupLatitude();
        this.pickupLongitude = valid.pickupLongitude();
        this.notes = blankToNull(valid.notes());
        this.stops = new ArrayList<>(valid.stops().stream()
                .sorted(Comparator.comparing(Stop::day).thenComparing(stop -> stop.minute() == null ? -1 : stop.minute()))
                .map(stop -> new TripStop(stop.day(), stop.minute(), stop.place().strip(), stop.latitude(), stop.longitude(),
                        blankToNull(stop.note()), stop.overnight()))
                .toList());
        this.distanceKm = estimateDistance();
    }

    /**
     * About how far the bus drives: from the pickup through each stop with a point, in order, and
     * back, along straight lines stretched by {@link #ROAD_FACTOR}.
     */
    int estimateDistance() {
        double km = 0;
        double lat = pickupLatitude;
        double lng = pickupLongitude;
        for (TripStop stop : stops) {
            if (stop.hasPoint()) {
                km += haversineKm(lat, lng, stop.getLatitude(), stop.getLongitude());
                lat = stop.getLatitude();
                lng = stop.getLongitude();
            }
        }
        km += haversineKm(lat, lng, pickupLatitude, pickupLongitude);
        return (int) Math.round(km * ROAD_FACTOR);
    }

    static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public void cancel() {
        cancelled = true;
    }

    /** Days the bus is needed, counting the first and the last. */
    public int days() {
        return (int) ChronoUnit.DAYS.between(startsOn, endsOn) + 1;
    }

    public boolean isOwnedBy(UUID userId) {
        return travellerId.equals(userId);
    }

    public UUID getTravellerId() { return travellerId; }
    public String getTravellerName() { return travellerName; }
    public String getTitle() { return title; }
    public TripPurpose getPurpose() { return purpose; }
    public int getGroupSize() { return groupSize; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public String getPickupPlace() { return pickupPlace; }
    public double getPickupLatitude() { return pickupLatitude; }
    public double getPickupLongitude() { return pickupLongitude; }
    public String getNotes() { return notes; }
    public int getDistanceKm() { return distanceKm; }
    public boolean isCancelled() { return cancelled; }
    public List<TripStop> getStops() { return List.copyOf(stops); }
}
