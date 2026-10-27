package com.marketwave.rental.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import static com.marketwave.rental.domain.Checks.blank;
import static com.marketwave.rental.domain.Checks.blankToNull;
import static com.marketwave.rental.domain.Checks.text;

/**
 * Someone who rents out vehicles: a business or a person, one per account. Its page shows who
 * they are, how to reach them, their vehicles and their reviews. Vehicles are what an admin
 * approves; the profile itself goes live with the first approved vehicle.
 */
@Entity
@Table(name = "rental_hosts")
public class Host extends BaseEntity {

    public record Profile(String name, HostKind kind, String about, String logoUrl, String coverUrl, String phone,
                          String whatsapp, String email, String address, String city, double latitude, double longitude) {

        /** @throws com.marketwave.commons.core.error.BadRequestException INVALID_HOST, listing every problem */
        public Profile validated() {
            new Checks("INVALID_HOST", "profile")
                    .check(text(name).length() >= 2 && text(name).length() <= 80, "name: 2 to 80 characters")
                    .check(kind != null, "kind: a business or a person")
                    .check(text(about).length() <= 3000, "about: at most 3000 characters")
                    .check(blank(logoUrl) || Checks.URL.matcher(logoUrl).matches(), "logoUrl: an uploaded image")
                    .check(blank(coverUrl) || Checks.URL.matcher(coverUrl).matches(), "coverUrl: an uploaded image")
                    .check(Checks.phone(phone), "phone: a number renters can call")
                    .check(blank(whatsapp) || Checks.phone(whatsapp), "whatsapp: a WhatsApp number, or leave it empty")
                    .check(blank(email) || Checks.EMAIL.matcher(email.strip()).matches(), "email: an email address, or leave it empty")
                    .check(text(address).length() <= 200, "address: at most 200 characters")
                    .check(text(city).length() >= 2 && text(city).length() <= 80, "city: 2 to 80 characters")
                    .check(Checks.inSriLanka(latitude, longitude), "location: put the pin where renters collect vehicles, in Sri Lanka")
                    .done();
            return this;
        }
    }

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false)
    private HostKind kind;

    @Column(name = "about")
    private String about;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(name = "cover_url")
    private String coverUrl;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "whatsapp")
    private String whatsapp;

    @Column(name = "email")
    private String email;

    @Column(name = "address")
    private String address;

    @Column(name = "city", nullable = false)
    private String city;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @Column(name = "rating_average")
    private BigDecimal ratingAverage;

    protected Host() {
    }

    public Host(UUID userId, String slugBase, Profile profile) {
        super(UuidV7.generate());
        this.userId = userId;
        this.slug = slugBase + "-" + getId().toString().substring(30);
        update(profile);
    }

    public void update(Profile profile) {
        Profile valid = profile.validated();
        this.name = valid.name().strip();
        this.kind = valid.kind();
        this.about = blankToNull(valid.about());
        this.logoUrl = blankToNull(valid.logoUrl());
        this.coverUrl = blankToNull(valid.coverUrl());
        this.phone = valid.phone().strip();
        this.whatsapp = blankToNull(valid.whatsapp());
        this.email = blankToNull(valid.email());
        this.address = blankToNull(valid.address());
        this.city = valid.city().strip();
        this.latitude = valid.latitude();
        this.longitude = valid.longitude();
    }

    /** The average over all its vehicles' shown reviews; empty without any. */
    public void rated(double average, int count) {
        ratingCount = count;
        ratingAverage = count == 0 ? null : BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP);
    }

    public UUID getUserId() { return userId; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public HostKind getKind() { return kind; }
    public String getAbout() { return about; }
    public String getLogoUrl() { return logoUrl; }
    public String getCoverUrl() { return coverUrl; }
    public String getPhone() { return phone; }
    public String getWhatsapp() { return whatsapp; }
    public String getEmail() { return email; }
    public String getAddress() { return address; }
    public String getCity() { return city; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public int getRatingCount() { return ratingCount; }
    public BigDecimal getRatingAverage() { return ratingAverage; }
}
