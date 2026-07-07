package com.marketwave.notification.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param frontendUrl          base of the links in emails
 * @param mailFrom             sender of activity emails
 * @param digestDelay          how long saved-search alerts wait, so a burst becomes one email
 * @param messageEmailThrottle at most one "new message" email per conversation per this window
 * @param retention            notifications older than this are deleted
 */
@ConfigurationProperties("marketwave.notification")
public record NotificationProperties(String frontendUrl, String mailFrom, Duration digestDelay,
                                     Duration messageEmailThrottle, Duration retention) {

    public NotificationProperties {
        frontendUrl = frontendUrl == null ? "http://localhost:3000" : frontendUrl.replaceAll("/+$", "");
        mailFrom = mailFrom == null ? "MarketWave <no-reply@marketwave.local>" : mailFrom;
        digestDelay = digestDelay == null ? Duration.ofMinutes(15) : digestDelay;
        messageEmailThrottle = messageEmailThrottle == null ? Duration.ofMinutes(30) : messageEmailThrottle;
        retention = retention == null ? Duration.ofDays(90) : retention;
    }
}
