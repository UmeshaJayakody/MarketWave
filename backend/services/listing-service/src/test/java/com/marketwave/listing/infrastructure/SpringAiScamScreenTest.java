package com.marketwave.listing.infrastructure;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.commons.ai.AiProperties;
import com.marketwave.listing.application.port.ScamScreen.AdText;
import com.marketwave.listing.domain.moderation.ScamSignal;
import com.marketwave.listing.infrastructure.ai.SpringAiScamScreen;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The scam screen against a stand-in chat model: its structured answer becomes a signal. */
class SpringAiScamScreenTest {

    private final AiGuard guard = new AiGuard(new AiProperties(Duration.ofSeconds(2), Duration.ofSeconds(5), 2, 50, 5,
            Duration.ofSeconds(30), 768), new SimpleMeterRegistry());

    private static ChatModel answering(String json) {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
            }
        };
    }

    private static final AdText AD = new AdText("Toyota Aqua", "I am working abroad. Send a deposit to reserve it.",
            "2017 Toyota Aqua", new BigDecimal("3500000"), "LKR");

    @Test
    void readsTheModelsRiskAndReason() {
        var screen = new SpringAiScamScreen(ChatClient.create(answering(
                "{\"risk\": \"high\", \"reason\": \"The seller is abroad and wants a deposit first.\"}")), guard);

        assertThat(screen.assess(AD)).contains(new ScamSignal(ScamSignal.Risk.HIGH, "The seller is abroad and wants a deposit first."));
    }

    @Test
    void anAnswerItCannotReadIsNoSignal() {
        assertThat(new SpringAiScamScreen(ChatClient.create(answering("{\"risk\": \"spicy\"}")), guard).assess(AD)).isEmpty();
        assertThat(new SpringAiScamScreen(ChatClient.create(answering("not json at all")), guard).assess(AD)).isEmpty();
    }
}
