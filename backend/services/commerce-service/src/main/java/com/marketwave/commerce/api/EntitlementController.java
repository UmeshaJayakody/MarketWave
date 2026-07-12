package com.marketwave.commerce.api;

import com.marketwave.commerce.application.EntitlementService;
import com.marketwave.commerce.application.EntitlementService.LedgerLine;
import com.marketwave.commerce.application.EntitlementService.Summary;
import com.marketwave.commons.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The signed-in seller's free ads left, paid slots, and ads waiting for a slot. */
@RestController
@RequestMapping("/api/v1/entitlements")
@Tag(name = "Billing")
public class EntitlementController {

    private final EntitlementService entitlements;

    public EntitlementController(EntitlementService entitlements) {
        this.entitlements = entitlements;
    }

    @GetMapping
    Summary summary(AuthenticatedUser user, @RequestParam(defaultValue = "LK") @Pattern(regexp = "[A-Z]{2}") String country) {
        return entitlements.summary(user.id(), country);
    }

    @GetMapping("/statement")
    List<LedgerLine> statement(AuthenticatedUser user) {
        return entitlements.statement(user.id());
    }
}
