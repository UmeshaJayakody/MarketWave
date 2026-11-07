package com.marketwave.search.infrastructure.ai;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.marketwave.commons.ai.AiGuard;
import com.marketwave.search.application.port.ComparisonWriter;
import com.marketwave.search.domain.compare.WriteUp;
import org.springframework.ai.chat.client.ChatClient;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static com.fasterxml.jackson.annotation.JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY;

/**
 * Asks the configured chat model for a comparison, as structured output (Spring AI derives a
 * JSON schema from {@link Answer} and parses the answer into it). It runs in the background,
 * so it may take longer than an interactive call; the service checks what comes back.
 */
public class SpringAiComparisonWriter implements ComparisonWriter {

    static final String INSTRUCTIONS = """
            You compare two vehicles for sale on MarketWave, a vehicle marketplace in Sri Lanka, for a buyer choosing
            between them. The facts call them FIRST and SECOND; in your sentences, call each by its year and model
            instead, e.g. "the 2017 Mustang".
            Use only the facts given about each ad and MarketWave's price check. Never write a number that is not in the
            facts: no fuel economy, service costs, resale values or prices of your own.
            - summary: two or three sentences on how they differ and which suits whom.
            - firstPros, firstCons, secondPros, secondCons: why each fact matters to a buyer, as short phrases, e.g.
              "Rs 7,800,000 cheaper to buy", "Three years newer", "43,800 km fewer on the clock". A difference is a pro
              for one vehicle and a con for the other; never list the same thing as both a pro and a con of one vehicle.
            - firstGoodFor, secondGoodFor: who each suits, e.g. city driving, a family, long trips, low running costs.
            - firstChecks, secondChecks: what to check on each before buying, e.g. service records, the hybrid battery, rust.
            - generalKnowledge: what is generally known about these models (reliability, parts, what owners like),
              worded as general knowledge and never as a fact about these vehicles. Leave it empty if unsure.
            - verdict: FIRST or SECOND if one is the better buy for most people, otherwise DEPENDS.
            - verdictReason: one sentence that agrees with the verdict.
            At most 4 items in each list. Plain English, short sentences, no markdown.
            """;

    /**
     * The answer as the model writes it, read leniently: small models often write one string where
     * the schema asks for a list ("generalKnowledge": "Both are reliable."), and add fields of their own.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Answer(String summary,
                  @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> firstPros, @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> firstCons,
                  @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> firstGoodFor, @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> firstChecks,
                  @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> secondPros, @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> secondCons,
                  @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> secondGoodFor, @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> secondChecks,
                  @JsonFormat(with = ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> generalKnowledge, String verdict, String verdictReason) {

        WriteUp toWriteUp() {
            return new WriteUp(summary, firstPros, firstCons, firstGoodFor, firstChecks, secondPros, secondCons, secondGoodFor,
                    secondChecks, generalKnowledge, verdict, verdictReason);
        }
    }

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
                .entity(Answer.class)).map(Answer::toWriteUp);
    }
}
