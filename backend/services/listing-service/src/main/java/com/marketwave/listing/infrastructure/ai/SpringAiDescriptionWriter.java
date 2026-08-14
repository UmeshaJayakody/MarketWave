package com.marketwave.listing.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.listing.application.port.DescriptionWriter;
import com.marketwave.listing.domain.assist.VehicleFacts;
import org.springframework.ai.chat.client.ChatClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Drafts descriptions with the configured chat model, from the facts only. */
public class SpringAiDescriptionWriter implements DescriptionWriter {

    static final String INSTRUCTIONS = """
            You write descriptions for vehicle ads on MarketWave, a marketplace in Sri Lanka, as the seller.
            Use only the facts given. Do not add anything about history, owners, servicing, accidents, condition
            or price that the facts do not say. Never include phone numbers, emails or links.
            Write 3 to 5 plain sentences, under 600 characters, friendly and factual. No headings, lists or emojis.
            """;

    private final ChatClient chat;
    private final AiGuard guard;

    public SpringAiDescriptionWriter(ChatClient chat, AiGuard guard) {
        this.chat = chat;
        this.guard = guard;
    }

    @Override
    public Optional<String> write(VehicleFacts facts) {
        return guard.call("listing.write-description", () -> chat.prompt()
                .system(INSTRUCTIONS)
                .user(describe(facts))
                .call()
                .content());
    }

    static String describe(VehicleFacts facts) {
        List<String> lines = new ArrayList<>();
        lines.add("Vehicle: " + facts.name());
        add(lines, "Body", facts.bodyType());
        add(lines, "Fuel", facts.fuel());
        add(lines, "Transmission", facts.transmission());
        add(lines, "Condition", facts.condition());
        if (facts.mileageKm() != null) {
            lines.add("Mileage: " + String.format(Locale.ROOT, "%,d km", facts.mileageKm()));
        }
        if (facts.engineCc() != null) {
            lines.add("Engine: " + facts.engineCc() + " cc");
        }
        add(lines, "Colour", facts.color());
        if (!facts.features().isEmpty()) {
            lines.add("Features: " + String.join(", ", facts.features()));
        }
        add(lines, "Viewing in", facts.city());
        return String.join("\n", lines);
    }

    private static void add(List<String> lines, String label, String value) {
        if (value != null && !value.isBlank()) {
            lines.add(label + ": " + value.strip());
        }
    }
}
