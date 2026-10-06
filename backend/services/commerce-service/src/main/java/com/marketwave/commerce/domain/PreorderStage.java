package com.marketwave.commerce.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;

/**
 * One step a pre-ordered vehicle goes through ("Leaving Japan", "At the port"), as the dealer
 * names it. The key stays the same when the dealer renames the step, so people already at it
 * stay at it.
 */
@Embeddable
public class PreorderStage {

    @Column(name = "stage_key", nullable = false)
    private String key;

    @Column(name = "label", nullable = false)
    private String label;

    protected PreorderStage() {
    }

    public PreorderStage(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String key() { return key; }
    public String label() { return label; }

    @Override
    public boolean equals(Object other) {
        return other instanceof PreorderStage stage && key.equals(stage.key) && label.equals(stage.label);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, label);
    }

    @Override
    public String toString() {
        return key + ":" + label;
    }
}
