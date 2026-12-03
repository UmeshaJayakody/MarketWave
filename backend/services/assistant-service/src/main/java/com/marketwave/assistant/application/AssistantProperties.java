package com.marketwave.assistant.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * {@code marketwave.assistant.*}
 *
 * @param anonymousPerDay  questions a day for someone not signed in (counted by address)
 * @param signedInPerDay   questions a day for an account
 * @param dailyTokenBudget tokens the whole site may spend on answers a day; past it, answers are
 *                         offline ones (search and help, no model) until midnight UTC
 * @param historyTurns     earlier messages the model reads again with each question
 * @param maxQuestionChars the longest question
 * @param keepAnonymous    how long an anonymous chat is kept after its last message
 * @param keepSignedIn     how long an account's chat is kept after its last message
 * @param idle             how long the model may go quiet (looking things up) before it's given up
 * @param total            the longest an answer may take
 */
@ConfigurationProperties("marketwave.assistant")
public record AssistantProperties(
        @DefaultValue("20") int anonymousPerDay,
        @DefaultValue("100") int signedInPerDay,
        @DefaultValue("2000000") long dailyTokenBudget,
        @DefaultValue("12") int historyTurns,
        @DefaultValue("1000") int maxQuestionChars,
        @DefaultValue("P1D") Duration keepAnonymous,
        @DefaultValue("P90D") Duration keepSignedIn,
        @DefaultValue("PT45S") Duration idle,
        @DefaultValue("PT2M") Duration total) {
}
