package org.motionstack.marketwave.advertisementservice.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "store_page_configs")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StorePageConfig {
    @Id
    @Column(name = "store_id")
    private UUID storeId;

    @Column(name = "primary_color", length = 20)
    private String primaryColor;

    @Column(name = "hero_text", length = 500)
    private String heroText;

    @Column(columnDefinition = "jsonb")
    private String sections;

    @Column(columnDefinition = "jsonb")
    private String layout;

    @Column(name = "meta_title", length = 255)
    private String metaTitle;

    @Column(name = "meta_description", columnDefinition = "TEXT")
    private String metaDescription;
}
