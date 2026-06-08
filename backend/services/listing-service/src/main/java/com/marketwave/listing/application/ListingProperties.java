package com.marketwave.listing.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * {@code marketwave.listing.*}. Bound as a configuration-properties bean, so values changed
 * in config-repo are re-bound on {@code /actuator/busrefresh} without a restart.
 *
 * @param slotPolicy AUTO grants every submission a slot immediately; SAGA waits for
 *                   commerce-service to reserve one (choreography saga)
 */
@ConfigurationProperties("marketwave.listing")
public record ListingProperties(Duration adLifetime, int maxPhotos, long maxPhotoBytes, SlotPolicy slotPolicy) {

    public enum SlotPolicy {
        AUTO,
        SAGA
    }

    public ListingProperties {
        adLifetime = adLifetime == null ? Duration.ofDays(60) : adLifetime;
        maxPhotos = maxPhotos <= 0 ? 20 : maxPhotos;
        maxPhotoBytes = maxPhotoBytes <= 0 ? 10 * 1024 * 1024 : maxPhotoBytes;
        slotPolicy = slotPolicy == null ? SlotPolicy.AUTO : slotPolicy;
    }
}
