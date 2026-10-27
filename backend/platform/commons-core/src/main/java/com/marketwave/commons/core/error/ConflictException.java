package com.marketwave.commons.core.error;

import java.util.Map;

/** The request conflicts with current state, e.g. a duplicate or a stale version (409). */
public class ConflictException extends MarketWaveException {

    public ConflictException(String code, String message) {
        super(code, message);
    }

    public ConflictException(String code, String message, Map<String, Object> details) {
        super(code, message, details);
    }

    public ConflictException(String message) {
        super("CONFLICT", message);
    }

    @Override
    public int status() {
        return 409;
    }
}
