package com.marketwave.station.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;

/** A kind of charger at an EV station: its plug, its power and how many there are. */
@Embeddable
public class Charger {

    @Enumerated(EnumType.STRING)
    @Column(name = "connector", nullable = false)
    private Connector connector;

    @Column(name = "power_kw", nullable = false)
    private BigDecimal powerKw;

    @Column(name = "how_many", nullable = false)
    private int howMany;

    protected Charger() {
    }

    public Charger(Connector connector, BigDecimal powerKw, int howMany) {
        this.connector = connector;
        this.powerKw = powerKw;
        this.howMany = howMany;
    }

    public Connector getConnector() { return connector; }
    public BigDecimal getPowerKw() { return powerKw; }
    public int getHowMany() { return howMany; }
}
