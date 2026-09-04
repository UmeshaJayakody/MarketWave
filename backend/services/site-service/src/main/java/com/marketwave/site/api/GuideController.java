package com.marketwave.site.api;

import com.marketwave.site.application.GuideService;
import com.marketwave.site.application.GuideService.GuidePage;
import com.marketwave.site.application.GuideService.GuideView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** Reviews & guides for readers: published articles only, anonymous and cacheable. */
@RestController
@RequestMapping("/api/v1/blog/guides")
@Tag(name = "Reviews & guides")
public class GuideController {

    private static final CacheControl SHORT = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final GuideService guides;

    public GuideController(GuideService guides) {
        this.guides = guides;
    }

    @GetMapping
    @Operation(summary = "Published guides, newest first",
            description = "category: REVIEW, BUYING_GUIDE, MAINTENANCE, SAFETY or NEWS (or review, buying-guide...). Pages start at 0; size up to 24.")
    ResponseEntity<GuidePage> list(@RequestParam(required = false) String category,
                                   @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok().cacheControl(SHORT).body(guides.published(category, page, size));
    }

    @GetMapping("/{slug}")
    ResponseEntity<GuideView> get(@PathVariable String slug) {
        return ResponseEntity.ok().cacheControl(SHORT).body(guides.publishedGuide(slug));
    }
}
