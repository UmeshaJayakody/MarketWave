package com.marketwave.search.domain;

/**
 * Dimensions counted next to the results ("Toyota (42)"). Each is counted with every other
 * filter applied but not its own (disjunctive facets), so choosing Toyota still shows how
 * many Hondas there are instead of collapsing the list to one entry.
 */
public enum Facet {
    CATEGORY,
    BRAND,
    /** Only counted once a make is chosen; models are meaningless across makes. */
    MODEL,
    BODY_TYPE,
    FUEL_TYPE,
    TRANSMISSION,
    CONDITION
}
