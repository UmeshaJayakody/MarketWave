package com.marketwave.commons.core.error;

import java.util.Map;

/** A downstream service is unavailable and no fallback applies (503). */
public class DependencyUnavailableException extends MarketWaveException {

    public DependencyUnavailableException(String code, String message) {
        super(code, message);
    }

    public DependencyUnavailableException(String code, String message, Map<String, Object> details) {
        super(code, message, details);
    }

    public DependencyUnavailableException(String message) {
        super("DEPENDENCY_UNAVAILABLE", message);
    }

    @Override
    public int status() {
        return 503;
    }
}
