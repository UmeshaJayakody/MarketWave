package com.marketwave.search.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.search.application.port.ComparisonWriter;
import com.marketwave.search.domain.compare.WriteUp;
import org.springframework.ai.chat.client.ChatClient;

import java.time.Duration;
import java.util.Optional;

/**
 * Asks the configured chat model for a comparison, as structured output (Spring AI derives a
 * JSON schema from {@link WriteUp} and parses the answer into it). It runs in the background,
 * so it may take longer than an interactive call; the service checks what comes back.
 */
public class SpringAiComparisonWriter implements ComparisonWriter {

    static final String INSTRUCTIONS = """
            You compare two vehicles for sale on MarketWave, a vehicle marketplace in Sri Lanka, for a buyer choosing
            between them. They are called FIRST and SECOND.
            Use only the facts given about each ad and MarketWave's price check. Never write a number that is not in the
            facts: no fuel economy, service costs, resale values or prices of your own.
            - summary: two or three sentences on how they differ and which suits whom.
            - firstPros, firstCons, secondPros, secondCons: each vehicle's strengths and weak points, from its facts.
            - firstGoodFor, secondGoodFor: who each suits, e.g. city driving, a family, long trips, low running costs.
            - firstChecks, secondChecks: what to check on each before buying, e.g. service records, the hybrid battery, rust.
            - generalKnowledge: what is generally known about these models (reliability, parts, what owners like),
              worded as general knowledge and never as a fact about these vehicles. Leave it empty if unsure.
            - verdict: FIRST or SECOND if one is the better buy for most people, otherwise DEPENDS.
            - verdictReason: one sentence.
            At most 4 items in each list. Plain English, short sentences, no markdown.
            """;

    private final ChatClient chat;
    private final AiGuard guard;
    private final String model;
    private final Duration timeout;

    public SpringAiComparisonWriter(ChatClient chat, AiGuard guard, String model, Duration timeout) {
        this.chat = chat;
        this.guard = guard;
        this.model = model;
        this.timeout = timeout;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public Optional<WriteUp> write(String brief) {
        return guard.call("search.compare", timeout, () -> chat.prompt()
                .system(INSTRUCTIONS)
                .user(brief)
                .call()
                .entity(WriteUp.class));
    }
}
