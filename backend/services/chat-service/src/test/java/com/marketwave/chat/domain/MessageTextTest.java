package com.marketwave.chat.domain;

import com.marketwave.commons.core.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MessageTextTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\n\n", "\u0000\u0007"})
    void rejectsEmptyMessages(String text) {
        assertThatThrownBy(() -> MessageText.normalize(text))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Write a message first");
    }

    @Test
    void rejectsMessagesOverTheLimit() {
        assertThatThrownBy(() -> MessageText.normalize("a".repeat(MessageText.MAX_LENGTH + 1)))
                .isInstanceOf(BadRequestException.class);
        assertThat(MessageText.normalize("a".repeat(MessageText.MAX_LENGTH))).hasSize(MessageText.MAX_LENGTH);
    }

    @Test
    void keepsLineBreaksButDropsControlCharactersAndExtraBlankLines() {
        assertThat(MessageText.normalize("  Hi\r\nIs it\u001b[31m available?\n\n\n\nThanks\t:)  "))
                .isEqualTo("Hi\nIs it[31m available?\n\nThanks\t:)");
    }

    @Test
    void previewsAreOneShortLine() {
        assertThat(MessageText.preview("Hello\n\nthere")).isEqualTo("Hello there");
        String preview = MessageText.preview("word ".repeat(60));
        assertThat(preview).hasSizeLessThanOrEqualTo(MessageText.PREVIEW_LENGTH).endsWith("…");
    }
}
