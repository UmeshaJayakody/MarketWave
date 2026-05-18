package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.dto.PaymentCreateRequest;
import org.motionstack.marketwave.advertisementservice.dto.PaymentResponse;
import org.motionstack.marketwave.advertisementservice.dto.PricingResponse;
import org.motionstack.marketwave.advertisementservice.model.Payment;
import org.motionstack.marketwave.advertisementservice.repository.PaymentRepository;
import org.motionstack.marketwave.advertisementservice.repository.PricingRuleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentRepository paymentRepo;
    private final PricingRuleRepository pricingRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/pricing")
    public List<PricingResponse> getPricing(@RequestParam(required = false) String country) {
        if (country != null) {
            return pricingRepo.findByCountry(country).stream()
                    .map(mapper::toResponse)
                    .collect(Collectors.toList());
        }
        return pricingRepo.findAll().stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/payments/create-session")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse createSession(@Valid @RequestBody PaymentCreateRequest req, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Payment entity = mapper.toEntity(req, userId);
        return mapper.toResponse(paymentRepo.save(entity));
    }

    @GetMapping("/api/payments/{id}")
    public PaymentResponse getById(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Payment p = paymentRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!p.getUserId().equals(userId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return mapper.toResponse(p);
    }

    @GetMapping("/api/me/payments")
    public List<PaymentResponse> myPayments(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        return paymentRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }
}
