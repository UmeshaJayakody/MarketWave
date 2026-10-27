package com.marketwave.commons.core.error;

import java.util.Map;

/** The requested resource does not exist, or is not visible to the caller (404). */
public class NotFoundException extends MarketWaveException {

    public NotFoundException(String resource, Object id) {
        super(resource.toUpperCase().replace(' ', '_') + "_NOT_FOUND",
                resource + " '" + id + "' was not found",
                Map.of("resource", resource, "id", String.valueOf(id)));
    }

    @Override
    public int status() {
        return 404;
    }
}
