package com.marketwave.commerce.api;

import com.marketwave.commerce.application.PreorderService;
import com.marketwave.commerce.application.PreorderService.Created;
import com.marketwave.commerce.application.PreorderService.Detail;
import com.marketwave.commerce.application.PreorderService.NewPreorder;
import com.marketwave.commerce.application.PreorderService.PreorderView;
import com.marketwave.commerce.application.PreorderService.SettingView;
import com.marketwave.commerce.domain.PreorderStatus;
import com.marketwave.commons.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Reservations ("preorders") on ads whose sellers take them. */
@RestController
@RequestMapping("/api/v1/preorders")
@Tag(name = "Reservations")
public class PreorderController {

    private final PreorderService preorders;

    public PreorderController(PreorderService preorders) {
        this.preorders = preorders;
    }

    public record SettingRequest(boolean enabled, @Size(max = 200) String note) {
    }

    public record CreateRequest(@NotNull UUID adId, @NotBlank @Size(max = 30) String phone, @Size(max = 1000) String message,
                                @DecimalMin("1") BigDecimal offerAmount) {
    }

    public record StatusRequest(@NotNull PreorderStatus status) {
    }

    public record MessageRequest(@NotBlank @Size(max = 2000) String body) {
    }

    @GetMapping("/settings/{adId}")
    SettingView setting(@PathVariable UUID adId) {
        return preorders.setting(adId);
    }

    @PutMapping("/settings/{adId}")
    SettingView changeSetting(AuthenticatedUser user, @PathVariable UUID adId, @Valid @RequestBody SettingRequest body) {
        return preorders.changeSetting(user, adId, body.enabled(), body.note());
    }

    @PostMapping
    @Operation(summary = "Reserve a vehicle; repeat with the same Idempotency-Key to get the same reservation back")
    ResponseEntity<PreorderView> create(AuthenticatedUser user,
                                        @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                                        @Valid @RequestBody CreateRequest body) {
        Created created = preorders.create(user, new NewPreorder(body.adId(), body.phone(), body.message(),
                body.offerAmount(), idempotencyKey));
        return ResponseEntity.status(created.created() ? HttpStatus.CREATED : HttpStatus.OK).body(created.preorder());
    }

    @GetMapping("/mine")
    List<PreorderView> mine(AuthenticatedUser user) {
        return preorders.mine(user);
    }

    @GetMapping("/inbox")
    List<PreorderView> inbox(AuthenticatedUser user, @RequestParam(required = false) PreorderStatus status) {
        return preorders.inbox(user, status);
    }

    @GetMapping("/{preorderId}")
    Detail get(AuthenticatedUser user, @PathVariable UUID preorderId) {
        return preorders.get(user, preorderId);
    }

    @PostMapping("/{preorderId}/status")
    Detail move(AuthenticatedUser user, @PathVariable UUID preorderId, @Valid @RequestBody StatusRequest body) {
        return preorders.move(user, preorderId, body.status());
    }

    @PostMapping("/{preorderId}/messages")
    Detail post(AuthenticatedUser user, @PathVariable UUID preorderId, @Valid @RequestBody MessageRequest body) {
        return preorders.post(user, preorderId, body.body());
    }
}
