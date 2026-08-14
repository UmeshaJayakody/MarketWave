package com.marketwave.listing.application;

import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.application.AdViews.OwnerAd;
import com.marketwave.listing.application.port.ScamScreen;
import com.marketwave.listing.domain.VehicleAd;
import com.marketwave.listing.domain.VehicleAdRepository;
import com.marketwave.listing.domain.moderation.ScamSignal;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Submitting an ad: first the AI scam check (a model call, so outside any transaction and
 * guarded: a slow or absent model means no signal, not a slow submit), then the submission
 * itself, in one transaction, with the signal for the moderation chain.
 */
@Service
public class AdSubmission {

    private final VehicleAdRepository ads;
    private final ScamScreen scamScreen;
    private final ListingCommands commands;
    private final TaxonomyService taxonomy;

    public AdSubmission(VehicleAdRepository ads, ScamScreen scamScreen, ListingCommands commands, TaxonomyService taxonomy) {
        this.ads = ads;
        this.scamScreen = scamScreen;
        this.commands = commands;
        this.taxonomy = taxonomy;
    }

    public OwnerAd submit(AuthenticatedUser user, UUID adId) {
        VehicleAd ad = ads.findById(adId).filter(found -> found.getOwnerId().equals(user.id()))
                .orElseThrow(() -> new NotFoundException("Ad", adId));
        var names = taxonomy.names();
        String vehicle = ad.getManufactureYear() + " " + names.brands().get(ad.getBrandId()).name() + " "
                         + names.models().get(ad.getModelId()).name();
        ScamSignal signal = scamScreen.assess(new ScamScreen.AdText(ad.getTitle(), ad.getDescription(), vehicle,
                ad.getPrice(), ad.getCurrency())).orElse(null);
        return commands.submit(user, adId, signal);
    }
}
