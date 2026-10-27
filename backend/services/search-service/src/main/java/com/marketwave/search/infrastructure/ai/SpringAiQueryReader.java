package com.marketwave.search.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.search.application.port.QueryReader;
import org.springframework.ai.chat.client.ChatClient;

import java.util.Optional;

/**
 * Asks the configured chat model to read a search sentence into fields, with structured
 * output (Spring AI derives a JSON schema from {@link Reading} and parses the answer into it).
 */
public class SpringAiQueryReader implements QueryReader {

    static final String INSTRUCTIONS = """
            You read searches typed on MarketWave, a vehicle marketplace, and say which filters they ask for.
            Fill a field only when the search states it or clearly implies it; otherwise leave it null.
            Never invent a make or model that is not named.
            - make, model: as written, e.g. "Toyota", "Land Cruiser Prado".
            - bodyType: one of sedan, hatchback, station wagon, coupe, convertible, suv, crossover, van, minivan,
              double cab, single cab, scooter, sport bike, three wheeler, lorry, bus. Room for a big family or
              seven seats means minivan.
            - fuel: PETROL, DIESEL, HYBRID, PLUGIN_HYBRID, ELECTRIC, CNG or LPG. Cheap to run means HYBRID.
            - transmission: AUTOMATIC, MANUAL, TIPTRONIC or CVT.
            - condition: BRAND_NEW, RECONDITIONED or USED.
            - priceMin, priceMax: whole amounts in the local currency (8 million is 8000000; 1 lakh is 100000).
            - yearMin, yearMax: years of manufacture.
            - mileageMax: kilometres.
            - place: a town or city, as written.
            - keywords: the words about what they want that fit no field, or null.
            """;

    private final ChatClient chat;
    private final AiGuard guard;

    public SpringAiQueryReader(ChatClient chat, AiGuard guard) {
        this.chat = chat;
        this.guard = guard;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public Optional<Reading> read(String query) {
        return guard.call("search.read-query", () -> chat.prompt()
                .system(INSTRUCTIONS)
                .user(query)
                .call()
                .entity(Reading.class));
    }
}
