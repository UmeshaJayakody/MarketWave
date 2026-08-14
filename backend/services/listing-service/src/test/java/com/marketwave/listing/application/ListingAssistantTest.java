package com.marketwave.listing.application;

import com.marketwave.listing.application.ListingAssistant.DescriptionDraft;
import com.marketwave.listing.application.ListingAssistant.DraftRequest;
import com.marketwave.listing.application.ListingAssistant.Source;
import com.marketwave.listing.application.TaxonomyService.BrandView;
import com.marketwave.listing.application.TaxonomyService.ModelView;
import com.marketwave.listing.application.TaxonomyService.Names;
import com.marketwave.listing.application.port.DescriptionWriter;
import com.marketwave.listing.domain.FuelType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ListingAssistantTest {

    private final TaxonomyService taxonomy = mock(TaxonomyService.class);
    private final DescriptionWriter writer = mock(DescriptionWriter.class);
    private final ListingAssistant assistant = new ListingAssistant(taxonomy, writer);
    private final DraftRequest aqua = new DraftRequest(1, 1, null, 2017, 62_000, FuelType.HYBRID, null, null, null, null,
            List.of("REVERSE_CAMERA"), "Kandy");

    {
        when(taxonomy.names()).thenReturn(new Names(Map.of(), Map.of(1, new BrandView(1, "toyota", "Toyota", true)),
                Map.of(1, new ModelView(1, 1, 1, "aqua", "Aqua")), Map.of()));
    }

    @Test
    void usesTheModelsDraftWhenItChecksOut() {
        when(writer.write(any())).thenReturn(Optional.of(
                "Selling my 2017 Toyota Aqua hybrid with 62,000 km and a reverse camera. Viewing in Kandy, message me."));

        DescriptionDraft draft = assistant.draftDescription(aqua);

        assertThat(draft.source()).isEqualTo(Source.AI);
        assertThat(draft.text()).startsWith("Selling my 2017 Toyota Aqua");
    }

    @Test
    void fallsBackToTheTemplateWhenTheModelInventsOrIsAway() {
        when(writer.write(any())).thenReturn(Optional.of(
                "Selling my 2017 Toyota Aqua, one owner, only 30,000 km, full service history at the agent."));
        assertThat(assistant.draftDescription(aqua).source()).isEqualTo(Source.TEMPLATE);

        when(writer.write(any())).thenReturn(Optional.empty());
        DescriptionDraft draft = assistant.draftDescription(aqua);
        assertThat(draft.source()).isEqualTo(Source.TEMPLATE);
        assertThat(draft.text()).isEqualTo("2017 Toyota Aqua, hybrid. 62,000 km on the clock. Features: reverse camera. "
                                           + "Viewing in Kandy. Message me to arrange a test drive.");
    }
}
