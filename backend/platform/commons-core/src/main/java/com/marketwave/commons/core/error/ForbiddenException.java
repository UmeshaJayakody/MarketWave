package com.marketwave.commons.core.error;

import java.util.Map;

/** The caller is authenticated but not allowed to do this (403). */
public class ForbiddenException extends MarketWaveException {

    public ForbiddenException(String code, String message) {
        super(code, message);
    }

    public ForbiddenException(String code, String message, Map<String, Object> details) {
        super(code, message, details);
    }

    public ForbiddenException(String message) {
        super("FORBIDDEN", message);
    }

    @Override
    public int status() {
        return 403;
    }
}
