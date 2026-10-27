package com.marketwave.listing.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.listing.application.port.ScamScreen;
import com.marketwave.listing.domain.moderation.ScamSignal;
import org.springframework.ai.chat.client.ChatClient;

import java.util.Locale;
import java.util.Optional;

/** Asks the configured chat model whether an ad shows signs of fraud, with structured output. */
public class SpringAiScamScreen implements ScamScreen {

    static final String INSTRUCTIONS = """
            You check vehicle ads on MarketWave, a marketplace in Sri Lanka, for signs of fraud. Warning signs:
            asking for an advance payment or deposit before viewing; payment by gift cards, crypto or money
            transfer services; a seller abroad or unable to meet; pressure to pay quickly; moving the deal off
            the platform; a story that is too good to be true. Most ads are honest: answer LOW unless the ad
            itself contains a warning sign. Answer risk LOW, MEDIUM or HIGH, and a one-sentence reason that
            quotes the ad.
            """;

    /** The model's answer, as structured output. */
    record Assessment(String risk, String reason) {
    }

    private final ChatClient chat;
    private final AiGuard guard;

    public SpringAiScamScreen(ChatClient chat, AiGuard guard) {
        this.chat = chat;
        this.guard = guard;
    }

    @Override
    public Optional<ScamSignal> assess(AdText ad) {
        String text = "Title: " + ad.title() + "\nVehicle: " + ad.vehicle() + "\nPrice: " + ad.price() + " " + ad.currency()
                      + "\nDescription: " + (ad.description() == null ? "(none)" : ad.description());
        return guard.call("listing.scam-screen", () -> chat.prompt().system(INSTRUCTIONS).user(text).call()
                        .entity(Assessment.class))
                .flatMap(assessment -> risk(assessment.risk()).map(risk -> new ScamSignal(risk, assessment.reason())));
    }

    private static Optional<ScamSignal.Risk> risk(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(ScamSignal.Risk.valueOf(value.strip().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
