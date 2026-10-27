package com.marketwave.commons.core.error;

import java.util.Map;

/** The request is malformed or fails validation (400). */
public class BadRequestException extends MarketWaveException {

    public BadRequestException(String code, String message) {
        super(code, message);
    }

    public BadRequestException(String code, String message, Map<String, Object> details) {
        super(code, message, details);
    }

    public BadRequestException(String message) {
        super("BAD_REQUEST", message);
    }

    @Override
    public int status() {
        return 400;
    }
}
