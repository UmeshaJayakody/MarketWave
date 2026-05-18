package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.*;
import org.motionstack.marketwave.advertisementservice.model.Preorder;
import org.motionstack.marketwave.advertisementservice.model.PreorderMessage;
import org.motionstack.marketwave.advertisementservice.repository.PreorderMessageRepository;
import org.motionstack.marketwave.advertisementservice.repository.PreorderRepository;
import org.motionstack.marketwave.advertisementservice.repository.VehicleAdRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class PreorderController {

    private final PreorderRepository preorderRepo;
    private final PreorderMessageRepository messageRepo;
    private final VehicleAdRepository adRepo;
    private final DtoMapper mapper;

    @PostMapping("/api/preorders")
    @ResponseStatus(HttpStatus.CREATED)
    public PreorderResponse create(@Valid @RequestBody PreorderRequest req, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Preorder entity = mapper.toEntity(req, userId);
        return mapper.toResponse(preorderRepo.save(entity));
    }

    @GetMapping("/api/me/preorders")
    public List<PreorderResponse> myPreorders(@RequestParam(required = false) String role, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        if ("seller".equals(role)) {
            List<UUID> adIds = adRepo.findByOwnerId(userId, Pageable.unpaged())
                    .stream().map(a -> a.getId()).collect(Collectors.toList());
            if (adIds.isEmpty()) return List.of();
            return preorderRepo.findByAdIdIn(adIds).stream()
                    .map(mapper::toResponse)
                    .collect(Collectors.toList());
        }
        return preorderRepo.findByCustomerId(userId).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @GetMapping("/api/preorders/{id}")
    public PreorderResponse getById(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Preorder p = preorderRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean isCustomer = userId.equals(p.getCustomerId());
        boolean isAdOwner = adRepo.findById(p.getAdId())
                .map(a -> userId.equals(a.getOwnerId())).orElse(false);
        if (!isCustomer && !isAdOwner) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return mapper.toResponse(p);
    }

    @PatchMapping("/api/preorders/{id}")
    public PreorderResponse updateStatus(@PathVariable UUID id, @RequestBody java.util.Map<String, String> body, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        Preorder p = preorderRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean isCustomer = userId.equals(p.getCustomerId());
        boolean isAdOwner = adRepo.findById(p.getAdId())
                .map(a -> userId.equals(a.getOwnerId())).orElse(false);
        if (!isCustomer && !isAdOwner) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (body.containsKey("status")) p.setStatus(body.get("status"));
        if (body.containsKey("note")) p.setNote(body.get("note"));
        return mapper.toResponse(preorderRepo.save(p));
    }

    @GetMapping("/api/preorders/{id}/messages")
    public List<PreorderMessageResponse> getMessages(@PathVariable UUID id, Authentication auth) {
        preorderRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return messageRepo.findByPreorderIdOrderByCreatedAtAsc(id).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/preorders/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public PreorderMessageResponse addMessage(@PathVariable UUID id,
                                               @Valid @RequestBody PreorderMessageRequest req,
                                               Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        preorderRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        PreorderMessage msg = mapper.toEntity(req, id, userId);
        return mapper.toResponse(messageRepo.save(msg));
    }
}
