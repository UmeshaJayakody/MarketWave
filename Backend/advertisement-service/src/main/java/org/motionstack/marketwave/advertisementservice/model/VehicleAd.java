package org.motionstack.marketwave.advertisementservice.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vehicle_ads")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VehicleAd {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "store_id")
    private UUID storeId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(name = "model_id")
    private Long modelId;

    @Column(name = "body_type_id")
    private Long bodyTypeId;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "year", nullable = false)
    private Integer year;

    private Integer mileage;

    @Column(name = "fuel_type")
    private String fuelType;

    private String transmission;

    private String condition;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 10)
    private String currency;

    @Column(nullable = false, length = 2)
    private String country;

    @Column(length = 100)
    private String city;

    private BigDecimal latitude;
    private BigDecimal longitude;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(name = "is_bidding_enabled")
    private Boolean isBiddingEnabled = false;

    @Column(name = "is_preorder_enabled")
    private Boolean isPreorderEnabled = false;

    @Column(name = "views")
    private Integer viewCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
