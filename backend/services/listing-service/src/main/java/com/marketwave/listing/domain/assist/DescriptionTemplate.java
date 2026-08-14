package com.marketwave.listing.domain.assist;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A plain description from the facts alone: what the assistant offers when no language model
 * is configured, or the model's draft does not pass {@link DraftCheck}.
 */
public final class DescriptionTemplate {

    private DescriptionTemplate() {
    }

    public static String write(VehicleFacts facts) {
        List<String> sentences = new ArrayList<>();
        StringBuilder first = new StringBuilder(facts.name());
        if (facts.bodyType() != null) {
            first.append(' ').append(facts.bodyType().toLowerCase(Locale.ROOT));
        }
        List<String> drive = new ArrayList<>();
        if (facts.fuel() != null) {
            drive.add(facts.fuel().toLowerCase(Locale.ROOT));
        }
        if (facts.transmission() != null) {
            drive.add(facts.transmission().toLowerCase(Locale.ROOT) + " transmission");
        }
        if (!drive.isEmpty()) {
            first.append(", ").append(String.join(" with ", drive));
        }
        if (facts.engineCc() != null) {
            first.append(", ").append(String.format(Locale.ROOT, "%,d", facts.engineCc())).append(" cc");
        }
        sentences.add(first + ".");
        List<String> state = new ArrayList<>();
        if (facts.condition() != null) {
            state.add(facts.condition());
        }
        if (facts.mileageKm() != null) {
            state.add(String.format(Locale.ROOT, "%,d km", facts.mileageKm()) + " on the clock");
        }
        if (facts.color() != null && !facts.color().isBlank()) {
            state.add(facts.color().strip().toLowerCase(Locale.ROOT));
        }
        if (!state.isEmpty()) {
            String joined = String.join(", ", state);
            sentences.add(Character.toUpperCase(joined.charAt(0)) + joined.substring(1) + ".");
        }
        if (!facts.features().isEmpty()) {
            sentences.add("Features: " + String.join(", ", facts.features()).toLowerCase(Locale.ROOT) + ".");
        }
        sentences.add(facts.city() == null || facts.city().isBlank()
                ? "Message me to arrange a viewing and test drive."
                : "Viewing in " + facts.city().strip() + ". Message me to arrange a test drive.");
        return String.join(" ", sentences);
    }
}
