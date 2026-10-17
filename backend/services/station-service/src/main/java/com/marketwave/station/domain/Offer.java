package com.marketwave.station.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** A deal the owner runs for a while ("Full service Rs 9,900 this month"), shown on the station and the map. */
@Entity
@Table(name = "offers")
public class Offer extends BaseEntity {

    public static final int MAX_ACTIVE = 10;
    private static final Pattern URL = Pattern.compile("^https?://\\S{1,490}$");

    /** @param priceLabel a short price or saving, "Rs 9,900" or "20% off" */
    public record Details(String title, String description, String priceLabel, String imageUrl, LocalDate startsOn,
                          LocalDate endsOn) {

        Details validated(LocalDate today) {
            List<String> problems = new ArrayList<>();
            String name = title == null ? "" : title.strip();
            if (name.length() < 2 || name.length() > 80) problems.add("title: 2 to 80 characters");
            if (description != null && description.strip().length() > 500) problems.add("description: at most 500 characters");
            if (priceLabel != null && priceLabel.strip().length() > 40) problems.add("priceLabel: at most 40 characters");
            if (imageUrl != null && !imageUrl.isBlank() && !URL.matcher(imageUrl).matches()) problems.add("imageUrl: an uploaded image");
            if (startsOn == null || endsOn == null || startsOn.isAfter(endsOn)) problems.add("dates: the offer starts before it ends");
            else if (endsOn.isBefore(today)) problems.add("endsOn: today or later");
            else if (startsOn.plusDays(366).isBefore(endsOn)) problems.add("dates: at most a year");
            if (!problems.isEmpty()) {
                throw new BadRequestException("INVALID_OFFER",
                        problems.size() == 1 ? "Check the offer: " + problems.getFirst() : "The offer has " + problems.size() + " problems",
                        Map.of("violations", problems));
            }
            return this;
        }
    }

    @Column(name = "station_id", nullable = false, updatable = false)
    private UUID stationId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "price_label")
    private String priceLabel;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    protected Offer() {
    }

    public Offer(UUID stationId, Details details, LocalDate today) {
        super(UuidV7.generate());
        this.stationId = stationId;
        apply(details.validated(today));
    }

    public void update(Details details, LocalDate today) {
        apply(details.validated(today));
    }

    private void apply(Details details) {
        this.title = details.title().strip();
        this.description = blankToNull(details.description());
        this.priceLabel = blankToNull(details.priceLabel());
        this.imageUrl = blankToNull(details.imageUrl());
        this.startsOn = details.startsOn();
        this.endsOn = details.endsOn();
    }

    public boolean isActiveOn(LocalDate day) {
        return !day.isBefore(startsOn) && !day.isAfter(endsOn);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getStationId() { return stationId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getPriceLabel() { return priceLabel; }
    public String getImageUrl() { return imageUrl; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
}
