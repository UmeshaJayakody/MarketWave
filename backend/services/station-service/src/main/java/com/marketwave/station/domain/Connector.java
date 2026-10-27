package com.marketwave.station.domain;

/** EV charging plugs found in Sri Lanka. */
public enum Connector {
    /** Combined Charging System (DC), most new cars. */
    CCS2,
    /** Mennekes (AC). */
    TYPE2,
    /** DC, older Nissan and Mitsubishi. */
    CHADEMO,
    /** Chinese standard (BYD and others imported from China). */
    GBT,
    /** J1772 (AC), older Japanese imports. */
    TYPE1
}
