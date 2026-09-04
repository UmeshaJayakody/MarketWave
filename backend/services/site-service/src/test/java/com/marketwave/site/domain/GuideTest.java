package com.marketwave.site.domain;

import com.marketwave.commons.core.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GuideTest {

    private static Guide.Content content(String body, String cover) {
        return new Guide.Content("Five checks before you buy", null, body, cover, Guide.Category.BUYING_GUIDE, null, "aqua",
                "  ", false);
    }

    @ParameterizedTest
    @CsvSource({"1, 1", "200, 1", "201, 2", "1000, 5"})
    void readingTimeIsTwoHundredWordsAMinuteRoundedUp(int words, int minutes) {
        assertThat(Guide.readingMinutes("word ".repeat(words))).isEqualTo(minutes);
    }

    @Test
    void publishingKeepsTheFirstPublicationDate() {
        Guide guide = new Guide("five-checks", UUID.randomUUID(), content("Text", null));
        Instant first = Instant.parse("2026-08-20T10:00:00Z");
        guide.publish(first);
        guide.unpublish();
        guide.publish(first.plusSeconds(3600));

        assertThat(guide.getPublishedAt()).isEqualTo(first);
        assertThat(guide.getByline()).isEqualTo(Guide.DEFAULT_BYLINE);
        // A model without a make means nothing to search with.
        assertThat(guide.getModelSlug()).isNull();
    }

    @Test
    void coversMustBeWebAddresses() {
        assertThatThrownBy(() -> new Guide("five-checks", UUID.randomUUID(), content("Text", "javascript:alert(1)")))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> new Guide("Five Checks!", UUID.randomUUID(), content("Text", null)))
                .isInstanceOf(BadRequestException.class);
    }
}
