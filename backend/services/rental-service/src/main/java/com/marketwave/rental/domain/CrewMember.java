package com.marketwave.rental.domain;

import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.UUID;

import static com.marketwave.rental.domain.Checks.blank;
import static com.marketwave.rental.domain.Checks.blankToNull;
import static com.marketwave.rental.domain.Checks.text;

/**
 * A driver or conductor on an operator's trip buses. Travellers choose a bus partly on its crew,
 * so their experience is shown in detail.
 */
@Entity
@Table(name = "trip_crew")
public class CrewMember extends BaseEntity {

    /**
     * @param busYears          drivers: years driving buses
     * @param licenceClass      drivers: e.g. "D" (heavy passenger)
     * @param accidentFreeYears drivers
     * @param languages         e.g. "Sinhala, Tamil, English"
     * @param regions           where they know the roads: "Hill country, the north"
     */
    public record Profile(CrewRole role, String name, String photoUrl, int yearsExperience, Integer busYears,
                          String licenceClass, Integer accidentFreeYears, boolean firstAidTrained, String languages,
                          String regions, String about) {

        /** @throws com.marketwave.commons.core.error.BadRequestException INVALID_CREW, listing every problem */
        public Profile validated() {
            boolean driver = role == CrewRole.DRIVER;
            new Checks("INVALID_CREW", "crew member")
                    .check(role != null, "role: driver or conductor")
                    .check(text(name).length() >= 2 && text(name).length() <= 80, "name: 2 to 80 characters")
                    .check(blank(photoUrl) || Checks.URL.matcher(photoUrl).matches(), "photoUrl: an uploaded image")
                    .check(yearsExperience >= 0 && yearsExperience <= 60, "yearsExperience: 0 to 60")
                    .check(!driver || (busYears != null && busYears >= 0 && busYears <= yearsExperience),
                            "busYears: how many of those years were on buses")
                    .check(!driver || (text(licenceClass).length() >= 1 && text(licenceClass).length() <= 20),
                            "licenceClass: the driving licence class")
                    .check(accidentFreeYears == null || (accidentFreeYears >= 0 && accidentFreeYears <= 60),
                            "accidentFreeYears: 0 to 60, or empty")
                    .check(text(languages).length() >= 2 && text(languages).length() <= 100, "languages: the languages they speak")
                    .check(text(regions).length() <= 300, "regions: at most 300 characters")
                    .check(text(about).length() <= 1000, "about: at most 1000 characters")
                    .done();
            return this;
        }
    }

    @Column(name = "host_id", nullable = false, updatable = false)
    private UUID hostId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private CrewRole role;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "photo_url")
    private String photoUrl;

    @Column(name = "years_experience", nullable = false)
    private int yearsExperience;

    @Column(name = "bus_years")
    private Integer busYears;

    @Column(name = "licence_class")
    private String licenceClass;

    @Column(name = "accident_free_years")
    private Integer accidentFreeYears;

    @Column(name = "first_aid_trained", nullable = false)
    private boolean firstAidTrained;

    @Column(name = "languages", nullable = false)
    private String languages;

    @Column(name = "regions")
    private String regions;

    @Column(name = "about")
    private String about;

    protected CrewMember() {
    }

    public CrewMember(UUID hostId, Profile profile) {
        super(UuidV7.generate());
        this.hostId = hostId;
        update(profile);
    }

    public void update(Profile profile) {
        Profile valid = profile.validated();
        boolean driver = valid.role() == CrewRole.DRIVER;
        this.role = valid.role();
        this.name = valid.name().strip();
        this.photoUrl = blankToNull(valid.photoUrl());
        this.yearsExperience = valid.yearsExperience();
        this.busYears = driver ? valid.busYears() : null;
        this.licenceClass = driver ? valid.licenceClass().strip() : null;
        this.accidentFreeYears = driver ? valid.accidentFreeYears() : null;
        this.firstAidTrained = valid.firstAidTrained();
        this.languages = valid.languages().strip();
        this.regions = blankToNull(valid.regions());
        this.about = blankToNull(valid.about());
    }

    public UUID getHostId() { return hostId; }
    public CrewRole getRole() { return role; }
    public String getName() { return name; }
    public String getPhotoUrl() { return photoUrl; }
    public int getYearsExperience() { return yearsExperience; }
    public Integer getBusYears() { return busYears; }
    public String getLicenceClass() { return licenceClass; }
    public Integer getAccidentFreeYears() { return accidentFreeYears; }
    public boolean isFirstAidTrained() { return firstAidTrained; }
    public String getLanguages() { return languages; }
    public String getRegions() { return regions; }
    public String getAbout() { return about; }
}
