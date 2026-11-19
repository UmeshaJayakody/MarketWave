package com.marketwave.assistant.application.port;

import com.marketwave.assistant.domain.Asker;

/** Questions per day per person, and the whole site's daily model budget. Shared by every replica. */
public interface AskLimits {

    /** Counts a question; false (and not counted) when the asker has already asked {@code perDay} today. */
    boolean tryAsk(Asker asker, int perDay);

    int askedToday(Asker asker);

    /** Adds tokens to today's total. */
    void spend(long tokens);

    long spentToday();
}
