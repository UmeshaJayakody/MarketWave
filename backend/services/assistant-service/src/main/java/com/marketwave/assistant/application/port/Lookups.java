package com.marketwave.assistant.application.port;

import com.marketwave.assistant.domain.Asker;
import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.domain.Topic;

import java.util.List;

/**
 * Answers without a model: what a question is plainly about (its {@link Topic}, with the town,
 * the kind of vehicle and the price the search's rules read in it), looked up directly.
 */
public interface Lookups {

    /**
     * @param summary what was looked up, as the answer says it: "charging stations near Colombo"
     * @param cards   what was found; empty when nothing matched, or for a question for the help
     */
    record Found(Topic topic, String summary, List<Card> cards) {
    }

    Found lookUp(String question, Asker asker);
}
