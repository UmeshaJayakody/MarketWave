package com.marketwave.search.application.port;

import com.marketwave.search.domain.compare.WriteUp;

import java.util.Optional;

/** A language model that writes a comparison from a brief of the two vehicles' facts. */
public interface ComparisonWriter {

    /** False without a chat model: comparisons are then facts and differences only. */
    boolean available();

    /** Which model writes, stored with each write-up: "ollama:qwen2.5:1.5b". */
    String model();

    /** Empty when the model fails, times out or is turned away (see AiGuard). */
    Optional<WriteUp> write(String brief);
}
