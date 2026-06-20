package com.marketwave.search.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.search.application.SavedSearchService;
import com.marketwave.search.application.SearchViews.SavedSearchView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A signed-in user's saved searches. Alerts for new matches go out as SavedSearchMatched events. */
@RestController
@RequestMapping("/api/v1/saved-searches")
@Tag(name = "Saved searches")
public class SavedSearchController {

    private final SavedSearchService savedSearches;

    public SavedSearchController(SavedSearchService savedSearches) {
        this.savedSearches = savedSearches;
    }

    /** {@code filters} are the search's URL parameters, e.g. {"brand": "toyota", "priceMax": "7000000"}. */
    public record SaveRequest(@NotBlank @Size(max = 100) String name, @NotNull Map<String, String> filters,
                              Boolean alertsEnabled) {
    }

    public record UpdateRequest(@Size(min = 1, max = 100) String name, Boolean alertsEnabled) {
    }

    @GetMapping
    @Operation(summary = "My saved searches, newest first")
    List<SavedSearchView> list(AuthenticatedUser user) {
        return savedSearches.list(user.id());
    }

    @PostMapping
    @Operation(summary = "Save a search", description = "At most 20 per user; alerts are on unless alertsEnabled is false.")
    ResponseEntity<SavedSearchView> save(AuthenticatedUser user, @Valid @RequestBody SaveRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(savedSearches.save(user.id(), body.name(), body.filters(),
                body.alertsEnabled() == null || body.alertsEnabled()));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Rename a saved search or switch its alerts on or off")
    SavedSearchView update(AuthenticatedUser user, @PathVariable UUID id, @Valid @RequestBody UpdateRequest body) {
        return savedSearches.update(user.id(), id, body.name(), body.alertsEnabled());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(AuthenticatedUser user, @PathVariable UUID id) {
        savedSearches.delete(user.id(), id);
        return ResponseEntity.noContent().build();
    }
}
