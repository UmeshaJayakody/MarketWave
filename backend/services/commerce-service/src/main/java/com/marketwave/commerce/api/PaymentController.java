package com.marketwave.commerce.api;

import com.marketwave.commerce.application.PaymentService;
import com.marketwave.commerce.application.PaymentService.CheckoutView;
import com.marketwave.commerce.application.PaymentService.PaymentView;
import com.marketwave.commerce.domain.SlotPack;
import com.marketwave.commerce.domain.WebhookEvent;
import com.marketwave.commons.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Buying ad slots, and the gateway's notifications about those payments. */
@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Billing")
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    public record CheckoutRequest(@Min(1) @Max(99) int categoryId, @NotNull SlotPack pack,
                                  @NotNull @Pattern(regexp = "[A-Z]{2}") String country) {
    }

    public record TestResult(boolean succeed) {
    }

    @PostMapping
    @Operation(summary = "Start buying slots; repeat with the same Idempotency-Key to get the same payment back")
    ResponseEntity<CheckoutView> checkout(AuthenticatedUser user,
                                          @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                                          @Valid @RequestBody CheckoutRequest body) {
        CheckoutView view = payments.checkout(user, body.categoryId(), body.pack(), body.country(), idempotencyKey);
        return ResponseEntity.status(view.created() ? HttpStatus.CREATED : HttpStatus.OK).body(view);
    }

    @GetMapping
    List<PaymentView> recent(AuthenticatedUser user) {
        return payments.recent(user);
    }

    @GetMapping("/{paymentId}")
    PaymentView get(AuthenticatedUser user, @PathVariable UUID paymentId) {
        return payments.get(user, paymentId);
    }

    /** Only with the mock gateway (local development): finish a test checkout. */
    @PostMapping("/{paymentId}/test-result")
    PaymentView testResult(AuthenticatedUser user, @PathVariable UUID paymentId, @RequestBody TestResult body) {
        return payments.simulate(user, paymentId, body.succeed());
    }

    /**
     * PayHere's server-to-server notification (form-encoded). Public, so trusted only when its
     * signature checks out; every call is stored, whatever its outcome.
     */
    @PostMapping(path = "/payhere/notify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ResponseEntity<String> payhereNotify(@RequestParam Map<String, String> notification) {
        WebhookEvent.Outcome outcome = payments.notify(notification);
        return outcome == WebhookEvent.Outcome.BAD_SIGNATURE
                ? ResponseEntity.badRequest().body(outcome.name())
                : ResponseEntity.ok(outcome.name());
    }
}
