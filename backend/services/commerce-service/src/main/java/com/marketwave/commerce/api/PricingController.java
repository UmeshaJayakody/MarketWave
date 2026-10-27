package com.marketwave.commerce.api;

import com.marketwave.commerce.application.PricingService;
import com.marketwave.commerce.application.PricingService.PriceList;
import com.marketwave.commerce.application.PricingService.RuleChange;
import com.marketwave.commerce.application.PricingService.RuleView;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/** What posting costs: public prices, and the rules behind them for admins. */
@RestController
@RequestMapping("/api/v1/pricing")
@Tag(name = "Pricing")
public class PricingController {

    private final PricingService pricing;

    public PricingController(PricingService pricing) {
        this.pricing = pricing;
    }

    public record RuleRequest(@NotNull @Pattern(regexp = "[A-Z]{2}") String country, @Min(1) @Max(99) Integer categoryId,
                              @NotNull LocalDate effectiveFrom, @Min(0) @Max(1000) int freeAdsPerMonth,
                              @NotNull @DecimalMin("0.01") BigDecimal slotPrice,
                              @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
    }

    @GetMapping
    ResponseEntity<PriceList> prices(@RequestParam(defaultValue = "LK") @Pattern(regexp = "[A-Z]{2}") String country) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic())
                .body(pricing.priceList(country));
    }

    @GetMapping("/rules")
    @PreAuthorize("hasRole('ADMIN')")
    List<RuleView> rules() {
        return pricing.allRules();
    }

    /** Sets the terms for a month; the first day of a future month schedules a price change. */
    @PutMapping("/rules")
    @PreAuthorize("hasRole('ADMIN')")
    RuleView setRule(@Valid @RequestBody RuleRequest body) {
        return pricing.setRule(new RuleChange(body.country(), body.categoryId(), body.effectiveFrom(),
                body.freeAdsPerMonth(), body.slotPrice(), body.currency()));
    }
}
