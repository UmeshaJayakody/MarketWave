package com.marketwave.listing.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.listing.application.TaxonomyService.Names;
import com.marketwave.listing.application.port.DescriptionWriter;
import com.marketwave.listing.domain.FuelType;
import com.marketwave.listing.domain.Transmission;
import com.marketwave.listing.domain.VehicleCondition;
import com.marketwave.listing.domain.VehicleFeature;
import com.marketwave.listing.domain.assist.DescriptionTemplate;
import com.marketwave.listing.domain.assist.DraftCheck;
import com.marketwave.listing.domain.assist.VehicleFacts;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Writes a first draft of an ad's description from what the seller has entered. A language
 * model writes it when one is configured and its draft passes {@link DraftCheck}; otherwise a
 * template does. Either way it is a draft: the seller edits it before posting.
 */
@Service
public class ListingAssistant {

    public enum Source { AI, TEMPLATE }

    public record DraftRequest(Integer brandId, Integer modelId, Integer bodyTypeId, Integer year, Integer mileageKm,
                               FuelType fuelType, Transmission transmission, VehicleCondition condition, String color,
                               Integer engineCc, List<String> features, String city) {
    }

    public record DescriptionDraft(String text, Source source) {
    }

    private final TaxonomyService taxonomy;
    private final DescriptionWriter writer;

    public ListingAssistant(TaxonomyService taxonomy, DescriptionWriter writer) {
        this.taxonomy = taxonomy;
        this.writer = writer;
    }

    public DescriptionDraft draftDescription(DraftRequest request) {
        VehicleFacts facts = facts(request);
        Optional<String> written = writer.write(facts).map(String::strip).filter(text -> DraftCheck.acceptable(text, facts));
        return written.map(text -> new DescriptionDraft(text, Source.AI))
                .orElseGet(() -> new DescriptionDraft(DescriptionTemplate.write(facts), Source.TEMPLATE));
    }

    private VehicleFacts facts(DraftRequest request) {
        if (request.brandId() == null || request.modelId() == null || request.year() == null) {
            throw new BadRequestException("VEHICLE_REQUIRED", "Choose the make, model and year first");
        }
        Names names = taxonomy.names();
        var brand = names.brands().get(request.brandId());
        var model = names.models().get(request.modelId());
        if (brand == null || model == null || model.brandId() != brand.id()) {
            throw new BadRequestException("INVALID_MODEL", "Choose a model of that make");
        }
        var body = request.bodyTypeId() == null ? null : names.bodyTypes().get(request.bodyTypeId());
        List<String> features = request.features() == null ? List.of() : request.features().stream()
                .map(key -> VehicleFeature.fromKey(key.toLowerCase(Locale.ROOT))).flatMap(Optional::stream)
                .map(VehicleFeature::label).toList();
        return new VehicleFacts(brand.name(), model.name(), request.year(), request.mileageKm(),
                body == null ? null : body.name(), words(request.fuelType()), words(request.transmission()),
                words(request.condition()), request.color(), request.engineCc(), features, request.city());
    }

    private static String words(Enum<?> value) {
        if (value == null) {
            return null;
        }
        String text = value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
