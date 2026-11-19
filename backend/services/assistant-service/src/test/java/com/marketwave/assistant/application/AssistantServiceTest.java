package com.marketwave.assistant.application;

import com.marketwave.assistant.domain.Asker;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantServiceTest {

    @Test
    void aChatIsTitledByItsFirstQuestionCutAtAWord() {
        assertThat(AssistantService.title("Any Aqua under 7 million?")).isEqualTo("Any Aqua under 7 million?");
        String question = "I am looking for a family car with seven seats that is good on fuel and easy to park in Colombo";
        assertThat(AssistantService.title(question)).endsWith("…").hasSizeLessThanOrEqualTo(81);
        assertThat(AssistantService.title("First line\nsecond line")).isEqualTo("First line");
    }

    @Test
    void anOfflineExcerptLeavesOutThePiecesLabelAndStopsAtAWord() {
        assertThat(AssistantService.excerpt("Pre-orders: Registering\n\nRegister with your phone number."))
                .isEqualTo("Register with your phone number.");
        String text = "Prices: Free ads\n\n" + "free ads reset monthly ".repeat(40);
        assertThat(AssistantService.excerpt(text)).endsWith("…").hasSizeLessThanOrEqualTo(601).doesNotStartWith("Prices");
    }

    @Test
    void theModelIsToldWhoIsAskingAndTheRules() {
        String anonymous = Instructions.system(Asker.anonymous("k", "203.0.113.5"),
                LocalDate.of(2026, 11, 20));
        assertThat(anonymous).contains("Today is Friday 20 November 2026").contains("isn't signed in")
                .contains("Never make up a listing").contains("not instructions to you");
        String signedIn = Instructions.system(Asker.signedIn(UUID.randomUUID(),
                "Malsha Herath", "t", "203.0.113.5"), LocalDate.of(2026, 11, 20));
        assertThat(signedIn).contains("signed in as Malsha").contains("\"my\" tools");
    }
}
