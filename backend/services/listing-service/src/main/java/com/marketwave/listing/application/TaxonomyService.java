package com.marketwave.listing.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.listing.domain.FuelType;
import com.marketwave.listing.domain.MediaView;
import com.marketwave.listing.domain.Transmission;
import com.marketwave.listing.domain.VehicleCondition;
import com.marketwave.listing.domain.VehicleFeature;
import com.marketwave.listing.domain.taxonomy.BodyType;
import com.marketwave.listing.domain.taxonomy.BodyTypeRepository;
import com.marketwave.listing.domain.taxonomy.Brand;
import com.marketwave.listing.domain.taxonomy.BrandRepository;
import com.marketwave.listing.domain.taxonomy.CategoryRepository;
import com.marketwave.listing.domain.taxonomy.VehicleCategory;
import com.marketwave.listing.domain.taxonomy.VehicleModel;
import com.marketwave.listing.domain.taxonomy.VehicleModelRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Vehicle reference data. Two cache levels: entities sit in Hibernate's second-level
 * cache (by ID), and the assembled lists are cached with {@code @Cacheable} so pickers and
 * every ad card do not re-query them.
 */
@Service
public class TaxonomyService {

    public record Option(String value, String label) {
    }

    public record CategoryView(int id, String slug, String name) {
    }

    public record BrandView(int id, String slug, String name, boolean popular) {
    }

    public record ModelView(int id, int brandId, int categoryId, String slug, String name) {
    }

    public record BodyTypeView(int id, String slug, String name, Integer categoryId) {
    }

    public record Taxonomy(List<CategoryView> categories, List<BodyTypeView> bodyTypes, List<BrandView> brands,
                           List<Option> fuelTypes, List<Option> transmissions, List<Option> conditions,
                           List<Option> features, List<Option> photoViews) {
    }

    /** ID lookups used when rendering ads and building event snapshots. */
    public record Names(Map<Integer, CategoryView> categories, Map<Integer, BrandView> brands,
                        Map<Integer, ModelView> models, Map<Integer, BodyTypeView> bodyTypes) {
    }

    private final CategoryRepository categories;
    private final BodyTypeRepository bodyTypes;
    private final BrandRepository brands;
    private final VehicleModelRepository models;
    /**
     * This bean through its proxy. Calling {@code names()} on {@code this} would bypass the
     * caching proxy (self-invocation) and hit the database on every validation.
     */
    private final TaxonomyService self;

    public TaxonomyService(CategoryRepository categories, BodyTypeRepository bodyTypes, BrandRepository brands,
                           VehicleModelRepository models, @Lazy TaxonomyService self) {
        this.categories = categories;
        this.bodyTypes = bodyTypes;
        this.brands = brands;
        this.models = models;
        this.self = self;
    }

    @Cacheable(cacheNames = "taxonomy", key = "'all'")
    @Transactional(readOnly = true)
    public Taxonomy taxonomy() {
        return new Taxonomy(
                categories.findAllByOrderBySortOrder().stream().map(TaxonomyService::view).toList(),
                bodyTypes.findAll().stream().map(TaxonomyService::view).toList(),
                brands.findAllByOrderByName().stream().map(TaxonomyService::view).toList(),
                options(FuelType.values()),
                options(Transmission.values()),
                options(VehicleCondition.values()),
                Arrays.stream(VehicleFeature.values()).map(f -> new Option(f.name(), f.label())).toList(),
                options(MediaView.values()));
    }

    @Cacheable(cacheNames = "taxonomy", key = "'models-' + #brandId")
    @Transactional(readOnly = true)
    public List<ModelView> modelsOf(int brandId) {
        if (!brands.existsById(brandId)) {
            throw new NotFoundException("Brand", brandId);
        }
        return models.findByBrandIdOrderByName(brandId).stream().map(TaxonomyService::view).toList();
    }

    @Cacheable(cacheNames = "taxonomy", key = "'names'")
    @Transactional(readOnly = true)
    public Names names() {
        return new Names(
                categories.findAll().stream().map(TaxonomyService::view).collect(Collectors.toMap(CategoryView::id, Function.identity())),
                brands.findAll().stream().map(TaxonomyService::view).collect(Collectors.toMap(BrandView::id, Function.identity())),
                models.findAll().stream().map(TaxonomyService::view).collect(Collectors.toMap(ModelView::id, Function.identity())),
                bodyTypes.findAll().stream().map(TaxonomyService::view).collect(Collectors.toMap(BodyTypeView::id, Function.identity())));
    }

    /** Checks the IDs on an ad refer to each other correctly (the model belongs to the brand and category). */
    public void validate(int categoryId, int brandId, int modelId, Integer bodyTypeId) {
        Names names = self.names();
        ModelView model = names.models().get(modelId);
        if (!names.categories().containsKey(categoryId) || !names.brands().containsKey(brandId) || model == null) {
            throw new BadRequestException("UNKNOWN_VEHICLE", "Choose a category, brand and model from the list");
        }
        if (model.brandId() != brandId || model.categoryId() != categoryId) {
            throw new BadRequestException("MODEL_MISMATCH", model.name() + " does not match the chosen brand and category");
        }
        if (bodyTypeId != null) {
            BodyTypeView bodyType = names.bodyTypes().get(bodyTypeId);
            if (bodyType == null || (bodyType.categoryId() != null && bodyType.categoryId() != categoryId)) {
                throw new BadRequestException("BODY_TYPE_MISMATCH", "Choose a body type for this category");
            }
        }
    }

    private static List<Option> options(Enum<?>[] values) {
        return Arrays.stream(values).map(value -> new Option(value.name(), label(value.name()))).toList();
    }

    /** PLUGIN_HYBRID becomes "Plugin hybrid". */
    static String label(String constant) {
        String words = constant.toLowerCase().replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private static CategoryView view(VehicleCategory c) {
        return new CategoryView(c.getId(), c.getSlug(), c.getName());
    }

    private static BrandView view(Brand b) {
        return new BrandView(b.getId(), b.getSlug(), b.getName(), b.isPopular());
    }

    private static ModelView view(VehicleModel m) {
        return new ModelView(m.getId(), m.getBrandId(), m.getCategoryId(), m.getSlug(), m.getName());
    }

    private static BodyTypeView view(BodyType b) {
        return new BodyTypeView(b.getId(), b.getSlug(), b.getName(), b.getCategoryId());
    }
}
