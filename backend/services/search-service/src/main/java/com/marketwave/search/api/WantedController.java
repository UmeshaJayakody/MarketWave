package com.marketwave.search.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.search.application.WantedService;
import com.marketwave.search.application.WantedService.MatchView;
import com.marketwave.search.application.WantedService.NewRequest;
import com.marketwave.search.application.WantedService.WantedView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The wanted board: buyers post what they are looking for, sellers offer what they have. */
@RestController
@RequestMapping("/api/v1/wanted")
@Tag(name = "Wanted requests")
public class WantedController {

    private final WantedService wanted;

    public WantedController(WantedService wanted) {
        this.wanted = wanted;
    }

    /** @param filters the same parameters as /vehicles (brand, body, priceMax, yearMin, near, ...) */
    public record PostRequest(@NotBlank @Size(max = 120) String title, @Size(max = 1000) String description,
                              Map<String, String> filters) {
    }

    public record OfferRequest(@NotNull UUID adId, @Size(max = 500) String message) {
    }

    @GetMapping
    @Operation(summary = "Open wanted requests, newest first")
    List<WantedView> board(@RequestParam(required = false) String country, @RequestParam(required = false) String category,
                           Optional<AuthenticatedUser> user) {
        return wanted.board(country, category, user);
    }

    @GetMapping("/mine")
    List<WantedView> mine(AuthenticatedUser user) {
        return wanted.mine(user);
    }

    @GetMapping("/{id}")
    WantedView get(@PathVariable UUID id, Optional<AuthenticatedUser> user) {
        return wanted.get(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Post a wanted request; new ads that fit are matched to it as they are published")
    WantedView post(AuthenticatedUser user, @Valid @RequestBody PostRequest body) {
        return wanted.post(user, new NewRequest(body.title(), body.description(), body.filters()));
    }

    @GetMapping("/{id}/matches")
    @Operation(summary = "Ads matched to your request: found automatically or offered by sellers")
    List<MatchView> matches(AuthenticatedUser user, @PathVariable UUID id) {
        return wanted.matches(user, id);
    }

    @PostMapping("/{id}/close")
    WantedView close(AuthenticatedUser user, @PathVariable UUID id) {
        return wanted.close(user, id);
    }

    @PostMapping("/{id}/offers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Offer one of your live ads to a buyer's request")
    MatchView offer(AuthenticatedUser user, @PathVariable UUID id, @Valid @RequestBody OfferRequest body) {
        return wanted.offer(user, id, body.adId(), body.message());
    }
}
