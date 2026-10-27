package com.marketwave.commons.core.error;

import java.util.Map;

/**
 * Base type for every error a service raises on purpose.
 * <p>
 * Each subclass maps to one HTTP status; {@code code} is a stable, machine-readable
 * identifier (e.g. {@code AD_NOT_FOUND}) that clients can switch on, independent of the
 * human-readable message. The web layer turns these into RFC 7807 problem details.
 */
public abstract class MarketWaveException extends RuntimeException {

    private final String code;
    private final transient Map<String, Object> details;

    protected MarketWaveException(String code, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    protected MarketWaveException(String code, String message) {
        this(code, message, Map.of());
    }

    /** HTTP status this error maps to. */
    public abstract int status();

    public String code() {
        return code;
    }

    public Map<String, Object> details() {
        return details;
    }
}
