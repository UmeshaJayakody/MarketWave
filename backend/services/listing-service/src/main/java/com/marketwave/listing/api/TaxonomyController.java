package com.marketwave.listing.api;

import com.marketwave.listing.application.TaxonomyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/v1/taxonomy")
@Tag(name = "Taxonomy", description = "Categories, brands, models and the option lists used by forms and filters")
public class TaxonomyController {

    private static final CacheControl ONE_HOUR = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

    private final TaxonomyService taxonomy;

    public TaxonomyController(TaxonomyService taxonomy) {
        this.taxonomy = taxonomy;
    }

    @GetMapping
    @Operation(summary = "Everything forms and filters need in one call")
    ResponseEntity<TaxonomyService.Taxonomy> taxonomy() {
        return ResponseEntity.ok().cacheControl(ONE_HOUR).body(taxonomy.taxonomy());
    }

    @GetMapping("/brands/{brandId}/models")
    @Operation(summary = "Models of a brand")
    ResponseEntity<List<TaxonomyService.ModelView>> models(@PathVariable int brandId) {
        return ResponseEntity.ok().cacheControl(ONE_HOUR).body(taxonomy.modelsOf(brandId));
    }
}
