package org.motionstack.marketwave.advertisementservice.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "garage_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GarageItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(name = "model_id")
    private Long modelId;

    private Integer year;
    private Integer mileage;

    @Column(length = 50)
    private String color;

    @Column(length = 50)
    private String vin;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "estimated_price", precision = 15, scale = 2)
    private BigDecimal estimatedPrice;

    @Column(length = 10)
    private String currency;

    @Column(name = "last_estimated_at")
    private Instant lastEstimatedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
}
