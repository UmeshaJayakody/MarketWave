package com.marketwave.identity.application;

/** Where a sign-in came from, shown on the "active sessions" page. */
public record ClientInfo(String userAgent, String ipAddress) {

    public static final ClientInfo UNKNOWN = new ClientInfo(null, null);
}
