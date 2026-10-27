package com.marketwave.rental.domain;

/** Whether the vehicle is rented to drive yourself, with the owner's driver, or either way. */
public enum DriverOption {
    SELF_DRIVE, WITH_DRIVER, EITHER;

    public boolean allows(boolean withDriver) {
        return this == EITHER || (withDriver ? this == WITH_DRIVER : this == SELF_DRIVE);
    }
}
