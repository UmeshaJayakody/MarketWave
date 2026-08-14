package com.marketwave.listing.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.application.ListingAssistant;
import com.marketwave.listing.application.ListingAssistant.DescriptionDraft;
import com.marketwave.listing.application.ListingAssistant.DraftRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Help while writing an ad. Signed-in sellers only: drafts may come from a paid model. */
@RestController
@RequestMapping("/api/v1/ads/assist")
@Tag(name = "Ads (seller)")
public class ListingAssistantController {

    private final ListingAssistant assistant;

    public ListingAssistantController(ListingAssistant assistant) {
        this.assistant = assistant;
    }

    @PostMapping("/description")
    @Operation(summary = "Draft a description from the vehicle's details",
            description = "Written by a language model when one is configured and its draft checks out, else from a template.")
    DescriptionDraft description(AuthenticatedUser user, @RequestBody DraftRequest request) {
        return assistant.draftDescription(request);
    }
}
