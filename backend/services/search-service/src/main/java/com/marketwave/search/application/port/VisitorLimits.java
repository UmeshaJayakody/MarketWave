package com.marketwave.search.application.port;

/**
 * How often one visitor may do something costly, counted across replicas. When the counter
 * can't be reached the visitor is let through: a limit protects the AI model, not the visitor.
 */
public interface VisitorLimits {

    /** Counts this try; false once {@code visitor} has done {@code action} {@code perHour} times this hour. */
    boolean allow(String action, String visitor, int perHour);
}
