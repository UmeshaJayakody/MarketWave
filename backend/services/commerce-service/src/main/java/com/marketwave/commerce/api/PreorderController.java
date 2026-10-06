package com.marketwave.commerce.api;

import com.marketwave.commerce.application.PreorderService;
import com.marketwave.commerce.application.PreorderService.AdView;
import com.marketwave.commerce.application.PreorderService.DealerAdView;
import com.marketwave.commerce.application.PreorderService.Detail;
import com.marketwave.commerce.application.PreorderService.NewRegistration;
import com.marketwave.commerce.application.PreorderService.Registered;
import com.marketwave.commerce.application.PreorderService.RegistrationView;
import com.marketwave.commerce.application.PreorderService.Settings;
import com.marketwave.commerce.application.PreorderService.Stats;
import com.marketwave.commerce.domain.PreorderSetting;
import com.marketwave.commons.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Pre-orders: buyers register for a dealer's vehicle on its way; the dealer works through them. */
@RestController
@RequestMapping("/api/v1/preorders")
@Tag(name = "Pre-orders")
public class PreorderController {

    private final PreorderService preorders;

    public PreorderController(PreorderService preorders) {
        this.preorders = preorders;
    }

    public record RegisterRequest(@NotNull UUID adId, @NotBlank @Size(max = 30) String phone,
                                  @Size(max = 1000) String message) {
    }

    public record StageRequest(@Size(max = 40) String key, @NotBlank @Size(max = PreorderSetting.MAX_LABEL) String label) {
    }

    public record SettingsRequest(@Min(1) @Max(PreorderSetting.MAX_PLACES) int places, boolean open,
                                  @Size(max = 200) String note, @Valid @Size(max = PreorderSetting.MAX_STAGES) List<StageRequest> stages) {
    }

    public record MoveRequest(@NotEmpty @Size(max = PreorderSetting.MAX_PLACES) List<UUID> preorderIds,
                              @NotBlank String stageKey, @Size(max = 500) String note) {
    }

    public record BroadcastRequest(@NotBlank @Size(max = 2000) String body,
                                   @Size(max = PreorderSetting.MAX_PLACES) List<UUID> preorderIds) {
    }

    public record DepositRequest(@NotNull @DecimalMin("1") BigDecimal amount, @Size(max = 60) String reference,
                                 @NotNull LocalDate paidOn) {
    }

    public record ReasonRequest(@Size(max = 300) String reason) {
    }

    public record MessageRequest(@NotBlank @Size(max = 2000) String body) {
    }

    public record Count(int count) {
    }

    // ── Anyone ──

    @GetMapping("/ads/{adId}")
    @Operation(summary = "A pre-order ad's places and stages, and whether it takes registrations")
    AdView ad(@PathVariable UUID adId) {
        return preorders.ad(adId);
    }

    // ── Buyers ──

    @PostMapping
    @Operation(summary = "Register for a pre-order; repeat with the same Idempotency-Key to get the same registration back")
    ResponseEntity<RegistrationView> register(AuthenticatedUser user,
                                              @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                                              @Valid @RequestBody RegisterRequest body) {
        Registered registered = preorders.register(user, new NewRegistration(body.adId(), body.phone(), body.message(),
                idempotencyKey));
        return ResponseEntity.status(registered.created() ? HttpStatus.CREATED : HttpStatus.OK).body(registered.registration());
    }

    @GetMapping("/mine")
    List<RegistrationView> mine(AuthenticatedUser user) {
        return preorders.mine(user);
    }

    @GetMapping("/{preorderId}")
    Detail get(AuthenticatedUser user, @PathVariable UUID preorderId) {
        return preorders.get(user, preorderId);
    }

    @PostMapping("/{preorderId}/cancel")
    Detail cancel(AuthenticatedUser user, @PathVariable UUID preorderId, @Valid @RequestBody ReasonRequest body) {
        return preorders.cancel(user, preorderId, body.reason());
    }

    @PostMapping("/{preorderId}/messages")
    Detail post(AuthenticatedUser user, @PathVariable UUID preorderId, @Valid @RequestBody MessageRequest body) {
        return preorders.post(user, preorderId, body.body());
    }

    // ── Dealers ──

    @GetMapping("/ads")
    @Operation(summary = "The dealer's pre-order ads with their places and stages")
    List<DealerAdView> dealerAds(AuthenticatedUser user) {
        return preorders.dealerAds(user);
    }

    @GetMapping("/stats")
    Stats stats(AuthenticatedUser user) {
        return preorders.stats(user);
    }

    @PutMapping("/ads/{adId}/settings")
    AdView changeSettings(AuthenticatedUser user, @PathVariable UUID adId, @Valid @RequestBody SettingsRequest body) {
        return preorders.changeSettings(user, adId, new Settings(body.places(), body.open(), body.note(),
                body.stages() == null ? null : body.stages().stream()
                        .map(stage -> new PreorderSetting.StageInput(stage.key(), stage.label())).toList()));
    }

    @GetMapping("/ads/{adId}/registrations")
    List<RegistrationView> registrations(AuthenticatedUser user, @PathVariable UUID adId) {
        return preorders.registrations(user, adId);
    }

    @PostMapping("/ads/{adId}/stage")
    @Operation(summary = "Move the chosen people to a stage, each told with the note")
    Count moveToStage(AuthenticatedUser user, @PathVariable UUID adId, @Valid @RequestBody MoveRequest body) {
        return new Count(preorders.moveToStage(user, adId, body.preorderIds(), body.stageKey(), body.note()));
    }

    @PostMapping("/ads/{adId}/broadcast")
    @Operation(summary = "One message to everyone still waiting, or to the chosen people")
    Count broadcast(AuthenticatedUser user, @PathVariable UUID adId, @Valid @RequestBody BroadcastRequest body) {
        return new Count(preorders.broadcast(user, adId, body.body(), body.preorderIds()));
    }

    @PostMapping("/{preorderId}/deposit")
    @Operation(summary = "Record a deposit the buyer paid the dealer directly")
    Detail recordDeposit(AuthenticatedUser user, @PathVariable UUID preorderId, @Valid @RequestBody DepositRequest body) {
        return preorders.recordDeposit(user, preorderId, body.amount(), body.reference(), body.paidOn());
    }

    @PostMapping("/{preorderId}/remove")
    Detail remove(AuthenticatedUser user, @PathVariable UUID preorderId, @Valid @RequestBody ReasonRequest body) {
        return preorders.remove(user, preorderId, body.reason());
    }
}
