package com.marketwave.listing.domain.garage;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.id.UuidV7;
import com.marketwave.commons.jpa.BaseEntity;
import com.marketwave.listing.domain.FuelType;
import com.marketwave.listing.domain.Transmission;
import com.marketwave.listing.domain.VehicleCondition;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.UUID;

/** A vehicle someone owns and keeps in My Garage, to know what it is worth. Not an ad. */
@Entity
@Table(name = "garage_vehicles")
public class GarageVehicle extends BaseEntity {

    /** What describes the vehicle; the make and model are checked against the taxonomy by the caller. */
    public record Details(int brandId, int modelId, int year, Integer mileageKm, FuelType fuelType,
                          Transmission transmission, VehicleCondition condition, String nickname, String country) {
    }

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "brand_id", nullable = false)
    private int brandId;

    @Column(name = "model_id", nullable = false)
    private int modelId;

    @Column(name = "manufacture_year", nullable = false)
    private int year;

    @Column(name = "mileage_km")
    private Integer mileageKm;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type")
    private FuelType fuelType;

    @Enumerated(EnumType.STRING)
    @Column(name = "transmission")
    private Transmission transmission;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition")
    private VehicleCondition condition;

    @Column(name = "nickname")
    private String nickname;

    @Column(name = "country", nullable = false)
    private String country;

    protected GarageVehicle() {
    }

    public GarageVehicle(UUID ownerId, Details details) {
        super(UuidV7.generate());
        this.ownerId = ownerId;
        change(details);
    }

    public void change(Details details) {
        if (details.mileageKm() != null && details.mileageKm() < 0) {
            throw new BadRequestException("INVALID_MILEAGE", "Mileage cannot be negative");
        }
        String name = details.nickname() == null || details.nickname().isBlank() ? null : details.nickname().strip();
        if (name != null && name.length() > 60) {
            throw new BadRequestException("INVALID_NICKNAME", "Keep the name under 60 characters");
        }
        this.brandId = details.brandId();
        this.modelId = details.modelId();
        this.year = details.year();
        this.mileageKm = details.mileageKm();
        this.fuelType = details.fuelType();
        this.transmission = details.transmission();
        this.condition = details.condition();
        this.nickname = name;
        this.country = details.country();
    }

    public boolean isOwnedBy(UUID user) {
        return ownerId.equals(user);
    }

    public UUID getOwnerId() { return ownerId; }
    public int getBrandId() { return brandId; }
    public int getModelId() { return modelId; }
    public int getYear() { return year; }
    public Integer getMileageKm() { return mileageKm; }
    public FuelType getFuelType() { return fuelType; }
    public Transmission getTransmission() { return transmission; }
    public VehicleCondition getCondition() { return condition; }
    public String getNickname() { return nickname; }
    public String getCountry() { return country; }
}
