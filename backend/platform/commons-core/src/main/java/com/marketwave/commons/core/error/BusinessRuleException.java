package com.marketwave.commons.core.error;

import java.util.Map;

/** A domain rule rejected the operation, e.g. an invalid state transition (422). */
public class BusinessRuleException extends MarketWaveException {

    public BusinessRuleException(String code, String message) {
        super(code, message);
    }

    public BusinessRuleException(String code, String message, Map<String, Object> details) {
        super(code, message, details);
    }

    public BusinessRuleException(String message) {
        super("BUSINESS_RULE_VIOLATION", message);
    }

    @Override
    public int status() {
        return 422;
    }
}
