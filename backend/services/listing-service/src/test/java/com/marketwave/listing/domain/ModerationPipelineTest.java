package com.marketwave.listing.domain;

import com.marketwave.listing.domain.moderation.ModerationPipeline;
import com.marketwave.listing.domain.moderation.ScamSignal;
import com.marketwave.listing.domain.moderation.ModerationReport;
import com.marketwave.listing.domain.moderation.ModerationSubject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ModerationPipelineTest {

    private final ModerationPipeline pipeline = ModerationPipeline.standard();

    private static ModerationSubject subject(String title, String description, String price, long approvedAds,
                                             boolean similar) {
        return new ModerationSubject(title, description, 1, 2017, new BigDecimal(price), "LKR", approvedAds, similar);
    }

    @Test
    void trustedSellerWithAnOrdinaryAdIsClean() {
        ModerationReport report = pipeline.evaluate(subject("Toyota Aqua 2017", "Well maintained.", "6750000", 3, false));

        assertThat(report.isClean()).isTrue();
    }

    @Test
    void prohibitedWordingBlocksAndStopsTheChain() {
        ModerationReport report = pipeline.evaluate(
                subject("Aqua without documents", "Call 077 123 4567", "100", 0, true));

        assertThat(report.blocked()).isTrue();
        // Later checks (contact details, price, duplicate, new seller) never ran.
        assertThat(report.findingCodes()).containsExactly("PROHIBITED_CONTENT");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Call me on 077 123 4567", "mail rajiv@example.com", "see www.example.com/aqua"})
    void contactDetailsInTextAreFlagged(String description) {
        ModerationReport report = pipeline.evaluate(subject("Toyota Aqua", description, "6750000", 3, false));

        assertThat(report.blocked()).isFalse();
        assertThat(report.findingCodes()).containsExactly("CONTACT_DETAILS_IN_TEXT");
    }

    @Test
    void collectsEveryFlagForAHuman() {
        ModerationReport report = pipeline.evaluate(subject("Toyota Aqua", "Clean car.", "150000", 0, true));

        assertThat(report.findingCodes()).containsExactly("PRICE_TOO_LOW", "POSSIBLE_DUPLICATE", "NEW_SELLER");
    }

    @Test
    void priceFloorAppliesOnlyToKnownCurrencies() {
        ModerationSubject usd = new ModerationSubject("Aqua", null, 1, 2017, new BigDecimal("1500"), "USD", 3, false);

        assertThat(pipeline.evaluate(usd).isClean()).isTrue();
    }

    @Test
    void aHighAiScamSignalSendsTheAdToAPersonButNeverRejectsIt() {
        ModerationSubject warned = new ModerationSubject("Toyota Aqua", "Pay a deposit by transfer, I am abroad", 1, 2017,
                new BigDecimal("6750000"), "LKR", 3, false,
                new ScamSignal(ScamSignal.Risk.HIGH, "It asks for a deposit while the seller is abroad."));
        ModerationReport report = ModerationPipeline.standard().evaluate(warned);
        assertThat(report.findingCodes()).containsExactly("AI_SCAM_SIGNAL");
        assertThat(report.blocked()).isFalse();
        assertThat(report.summary()).contains("deposit while the seller is abroad");

        ModerationSubject unsure = new ModerationSubject("Toyota Aqua", "Lovely car", 1, 2017, new BigDecimal("6750000"),
                "LKR", 3, false, new ScamSignal(ScamSignal.Risk.MEDIUM, "Hard to say."));
        assertThat(ModerationPipeline.standard().evaluate(unsure).isClean()).isTrue();
    }
}

