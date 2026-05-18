package org.motionstack.marketwave.advertisementservice.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.util.UUID;

@Entity
@Table(name = "vehicle_ad_likes",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "ad_id"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VehicleAdLike {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "ad_id", nullable = false)
    private UUID adId;
}
