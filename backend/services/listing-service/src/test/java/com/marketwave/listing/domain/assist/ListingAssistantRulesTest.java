package com.marketwave.listing.domain.assist;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ListingAssistantRulesTest {

    private static final VehicleFacts AQUA = new VehicleFacts("Toyota", "Aqua", 2017, 62_000, "Hatchback", "Hybrid",
            "Automatic", "Used", "Pearl white", 1500, List.of("Reverse camera", "Push start"), "Kandy");

    @Test
    void theTemplateSaysWhatTheSellerEnteredAndNothingElse() {
        assertThat(DescriptionTemplate.write(AQUA)).isEqualTo(
                "2017 Toyota Aqua hatchback, hybrid with automatic transmission, 1,500 cc. Used, 62,000 km on the clock, "
                + "pearl white. Features: reverse camera, push start. Viewing in Kandy. Message me to arrange a test drive.");
        VehicleFacts bare = new VehicleFacts("Honda", "Fit", 2015, null, null, null, null, null, null, null, List.of(), null);
        assertThat(DescriptionTemplate.write(bare)).isEqualTo("2015 Honda Fit. Message me to arrange a viewing and test drive.");
    }

    @Test
    void aDraftAboutThisVehicleUsingItsOwnNumbersPasses() {
        assertThat(DraftCheck.acceptable("""
                Selling my 2017 Toyota Aqua in pearl white, a smooth hybrid with an automatic gearbox and 62,000 km.
                It has a reverse camera and push start. Viewing in Kandy, message me to see it.""", AQUA)).isTrue();
        assertThat(DraftCheck.acceptable("My 2017 Toyota Aqua, around 62k km, 1.5L hybrid, 5 seats, comfortable and economical.",
                AQUA)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Too short.",
            "Selling my 2017 Toyota Aqua with only 45,000 km, one careful owner, full agent service history.",
            "Selling my 2017 Toyota Aqua, hybrid and automatic. Call 077 123 4567 for details and a test drive.",
            "Selling a lovely 2017 Toyota Prius, hybrid and automatic, well kept and ready to drive away today.",
            "Selling my 2017 Toyota Aqua, hybrid and automatic, send advance to reserve it before someone else does."})
    void aDraftThatInventsNumbersOrBreaksTheRulesFails(String draft) {
        assertThat(DraftCheck.acceptable(draft, AQUA)).isFalse();
    }
}
