package com.marketwave.site.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.core.text.Slugs;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.util.Locale;
import java.util.UUID;

/**
 * A dealer's store: its public profile, shown on its website and next to its ads. The handle
 * is its subdomain ({@code toyotalanka.marketwave.lk}) and never changes, so links keep working.
 */
@Entity
@Table(name = "stores")
public class Store extends BaseEntity {

    @Column(name = "handle", nullable = false, updatable = false, columnDefinition = "citext")
    private String handle;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "tagline")
    private String tagline;

    @Column(name = "description")
    private String description;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(name = "cover_url")
    private String coverUrl;

    @Column(name = "phone")
    private String phone;

    @Column(name = "whatsapp")
    private String whatsapp;

    @Column(name = "email")
    private String email;

    @Column(name = "address")
    private String address;

    @Column(name = "city")
    private String city;

    @Column(name = "country", nullable = false)
    private String country;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    /** JSON array of {day, open, close}; validated by the application before it gets here. */
    @Column(name = "opening_hours", nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "CAST(? AS jsonb)")
    private String openingHours;

    @Column(name = "facebook_url")
    private String facebookUrl;

    @Column(name = "instagram_url")
    private String instagramUrl;

    @Column(name = "youtube_url")
    private String youtubeUrl;

    @Column(name = "tiktok_url")
    private String tiktokUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StoreStatus status;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    protected Store() {
    }

    public Store(String handle, String name, String country, String city, String phone, UUID createdBy) {
        super(UuidV7.generate());
        String normalized = handle == null ? "" : handle.strip().toLowerCase(Locale.ROOT);
        if (!Slugs.isValidHandle(normalized)) {
            throw new BadRequestException("INVALID_HANDLE",
                    "A web address needs 3-40 lower-case letters, digits or single dashes, starting with a letter");
        }
        this.handle = normalized;
        this.country = country;
        this.city = city;
        this.phone = phone;
        this.createdBy = createdBy;
        this.status = StoreStatus.ACTIVE;
        this.openingHours = "[]";
        rename(name);
    }

    public void rename(String newName) {
        String trimmed = newName == null ? "" : newName.strip();
        if (trimmed.length() < 2 || trimmed.length() > 80) {
            throw new BadRequestException("INVALID_NAME", "The store name needs 2-80 characters");
        }
        this.name = trimmed;
    }

    /** Everything on the profile except the handle. */
    public void updateProfile(Profile profile) {
        rename(profile.name());
        this.tagline = profile.tagline();
        this.description = profile.description();
        this.logoUrl = profile.logoUrl();
        this.coverUrl = profile.coverUrl();
        this.phone = profile.phone();
        this.whatsapp = profile.whatsapp();
        this.email = profile.email();
        this.address = profile.address();
        this.city = profile.city();
        this.country = profile.country();
        this.latitude = profile.latitude();
        this.longitude = profile.longitude();
        this.openingHours = profile.openingHoursJson();
        this.facebookUrl = profile.facebookUrl();
        this.instagramUrl = profile.instagramUrl();
        this.youtubeUrl = profile.youtubeUrl();
        this.tiktokUrl = profile.tiktokUrl();
    }

    public record Profile(String name, String tagline, String description, String logoUrl, String coverUrl,
                          String phone, String whatsapp, String email, String address, String city, String country,
                          Double latitude, Double longitude, String openingHoursJson, String facebookUrl,
                          String instagramUrl, String youtubeUrl, String tiktokUrl) {
    }

    public void suspend() {
        status = StoreStatus.SUSPENDED;
    }

    public void reactivate() {
        status = StoreStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == StoreStatus.ACTIVE;
    }

    public String getHandle() { return handle; }
    public String getName() { return name; }
    public String getTagline() { return tagline; }
    public String getDescription() { return description; }
    public String getLogoUrl() { return logoUrl; }
    public String getCoverUrl() { return coverUrl; }
    public String getPhone() { return phone; }
    public String getWhatsapp() { return whatsapp; }
    public String getEmail() { return email; }
    public String getAddress() { return address; }
    public String getCity() { return city; }
    public String getCountry() { return country; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public String getOpeningHours() { return openingHours; }
    public String getFacebookUrl() { return facebookUrl; }
    public String getInstagramUrl() { return instagramUrl; }
    public String getYoutubeUrl() { return youtubeUrl; }
    public String getTiktokUrl() { return tiktokUrl; }
    public StoreStatus getStatus() { return status; }
    public UUID getCreatedBy() { return createdBy; }
}
