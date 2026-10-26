package com.marketwave.rental.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.LocalDate;

/**
 * One stop on a trip's schedule: where the group goes on a day, perhaps at a time, and whether
 * they stay the night there. A town picked on the map has its point, which the distance uses.
 */
@Embeddable
public class TripStop {

    @Column(name = "day", nullable = false)
    private LocalDate day;

    /** Minutes after midnight, Sri Lanka time; null for "some time that day". */
    @Column(name = "minute")
    private Integer minute;

    @Column(name = "place", nullable = false)
    private String place;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "note")
    private String note;

    @Column(name = "overnight", nullable = false)
    private boolean overnight;

    protected TripStop() {
    }

    public TripStop(LocalDate day, Integer minute, String place, Double latitude, Double longitude, String note, boolean overnight) {
        this.day = day;
        this.minute = minute;
        this.place = place;
        this.latitude = latitude;
        this.longitude = longitude;
        this.note = note;
        this.overnight = overnight;
    }

    public boolean hasPoint() {
        return latitude != null && longitude != null;
    }

    public LocalDate getDay() { return day; }
    public Integer getMinute() { return minute; }
    public String getPlace() { return place; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public String getNote() { return note; }
    public boolean isOvernight() { return overnight; }
}
