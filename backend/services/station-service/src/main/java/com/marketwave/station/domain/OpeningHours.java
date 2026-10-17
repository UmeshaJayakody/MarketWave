package com.marketwave.station.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Locale;

/** One day's hours, in Sri Lanka time. A day without hours is closed. */
@Embeddable
public class OpeningHours {

    @Column(name = "day", nullable = false)
    private String day;

    @Column(name = "opens", nullable = false)
    private LocalTime opens;

    @Column(name = "closes", nullable = false)
    private LocalTime closes;

    protected OpeningHours() {
    }

    public OpeningHours(DayOfWeek day, LocalTime opens, LocalTime closes) {
        this.day = code(day);
        this.opens = opens;
        this.closes = closes;
    }

    /** "MON" for Monday. */
    public static String code(DayOfWeek day) {
        return day.name().substring(0, 3);
    }

    public static DayOfWeek dayOf(String code) {
        String upper = code.toUpperCase(Locale.ROOT);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (code(day).equals(upper)) {
                return day;
            }
        }
        throw new IllegalArgumentException("Unknown day " + code);
    }

    public boolean covers(DayOfWeek on, LocalTime at) {
        return getDay() == on && !at.isBefore(opens) && at.isBefore(closes);
    }

    public DayOfWeek getDay() { return dayOf(day); }
    public LocalTime getOpens() { return opens; }
    public LocalTime getCloses() { return closes; }
}
