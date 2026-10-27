package com.marketwave.station.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/**
 * Something the station does, with its price (null: ask) and how long it takes. The key stays
 * the same when the owner renames it, so bookings keep pointing at it.
 */
@Embeddable
public class ServiceItem {

    @Column(name = "item_key", nullable = false)
    private String key;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "price")
    private BigDecimal price;

    @Column(name = "minutes")
    private Integer minutes;

    protected ServiceItem() {
    }

    public ServiceItem(String key, String name, String description, BigDecimal price, Integer minutes) {
        this.key = key;
        this.name = name;
        this.description = description;
        this.price = price;
        this.minutes = minutes;
    }

    public String getKey() { return key; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public Integer getMinutes() { return minutes; }
}
