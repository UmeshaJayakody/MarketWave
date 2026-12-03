package com.marketwave.assistant.application.port;

import com.marketwave.assistant.domain.AnswerPart;
import com.marketwave.assistant.domain.Asker;
import com.marketwave.assistant.domain.Turn;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.function.Supplier;

/**
 * The language model with MarketWave's tools: it streams an answer, looking things up as it
 * goes (what the tools find comes as {@link AnswerPart.Found}). The account tools are only
 * offered when the asker is signed in.
 */
public interface AnswerModel {

    record Prompt(String system, List<Turn> history, String question, Asker asker) {
    }

    boolean available();

    /** "ollama:qwen2.5:1.5b", "openai:gpt-4.1-mini": kept with each answer. */
    String id();

    /** @param offline what to stream instead when the model can't answer (turned away, failing, silent) */
    Flux<AnswerPart> answer(Prompt prompt, Supplier<Flux<AnswerPart>> offline);
}
