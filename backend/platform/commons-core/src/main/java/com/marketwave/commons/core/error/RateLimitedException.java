package com.marketwave.commons.core.error;

import java.util.Map;

/** The caller exceeded a usage limit (429). */
public class RateLimitedException extends MarketWaveException {

    public RateLimitedException(String code, String message) {
        super(code, message);
    }

    public RateLimitedException(String code, String message, Map<String, Object> details) {
        super(code, message, details);
    }

    public RateLimitedException(String message) {
        super("RATE_LIMITED", message);
    }

    @Override
    public int status() {
        return 429;
    }
}
