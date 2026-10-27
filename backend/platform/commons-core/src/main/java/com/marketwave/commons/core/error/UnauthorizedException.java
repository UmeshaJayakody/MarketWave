package com.marketwave.commons.core.error;

import java.util.Map;

/** Authentication is missing or invalid (401). */
public class UnauthorizedException extends MarketWaveException {

    public UnauthorizedException(String code, String message) {
        super(code, message);
    }

    public UnauthorizedException(String code, String message, Map<String, Object> details) {
        super(code, message, details);
    }

    public UnauthorizedException(String message) {
        super("UNAUTHORIZED", message);
    }

    @Override
    public int status() {
        return 401;
    }
}
