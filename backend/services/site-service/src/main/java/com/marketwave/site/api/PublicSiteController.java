package com.marketwave.site.api;

import com.marketwave.site.application.BlogService;
import com.marketwave.site.application.SiteService;
import com.marketwave.site.application.StoreViews.BlogPostSummary;
import com.marketwave.site.application.StoreViews.BlogPostView;
import com.marketwave.site.application.StoreViews.PublishedSite;
import com.marketwave.site.application.StoreViews.SiteAccounts;
import com.marketwave.site.application.StoreViews.TemplateView;
import com.marketwave.site.application.TemplateCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/** What dealer websites render, for anyone. */
@RestController
@Tag(name = "Dealer sites (public)")
public class PublicSiteController {

    private final SiteService sites;
    private final BlogService blog;
    private final TemplateCatalog templates;

    public PublicSiteController(SiteService sites, BlogService blog, TemplateCatalog templates) {
        this.sites = sites;
        this.blog = blog;
        this.templates = templates;
    }

    @GetMapping("/api/v1/sites/{handle}")
    @Operation(summary = "A dealer's live website and store profile", description = "document is null until the first publish.")
    PublishedSite site(@PathVariable String handle) {
        return sites.published(handle);
    }

    @GetMapping("/api/v1/sites/{handle}/accounts")
    @Operation(summary = "Whether the site takes customer accounts, and how its emails look",
            description = "For identity-service and notification-service.")
    SiteAccounts accounts(@PathVariable String handle) {
        return sites.accounts(handle);
    }

    @GetMapping("/api/v1/sites/{handle}/posts")
    List<BlogPostSummary> posts(@PathVariable String handle, @RequestParam(defaultValue = "10") int limit) {
        return blog.publishedPosts(handle, limit);
    }

    @GetMapping("/api/v1/sites/{handle}/posts/{slug}")
    BlogPostView post(@PathVariable String handle, @PathVariable String slug) {
        return blog.publishedPost(handle, slug);
    }

    @GetMapping("/api/v1/themes/templates")
    @Operation(summary = "Starter templates for new sites")
    ResponseEntity<List<TemplateView>> templates() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic()).body(templates.list());
    }
}
