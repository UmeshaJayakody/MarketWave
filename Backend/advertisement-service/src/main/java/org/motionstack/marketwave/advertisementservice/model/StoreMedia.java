package org.motionstack.marketwave.advertisementservice.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "store_media")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StoreMedia {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String url;

    @Column(name = "media_type", nullable = false)
    private String mediaType;

    @Column(name = "media_view", nullable = false)
    private String mediaView;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;
}
