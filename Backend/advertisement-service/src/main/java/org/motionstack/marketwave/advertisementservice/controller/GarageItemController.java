package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.dto.GarageItemRequest;
import org.motionstack.marketwave.advertisementservice.dto.GarageItemResponse;
import org.motionstack.marketwave.advertisementservice.model.GarageItem;
import org.motionstack.marketwave.advertisementservice.repository.GarageItemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class GarageItemController {

    private final GarageItemRepository garageRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/garage-items")
    public List<GarageItemResponse> getMyItems(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        return garageRepo.findByUserId(userId).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/garage-items")
    @ResponseStatus(HttpStatus.CREATED)
    public GarageItemResponse create(@Valid @RequestBody GarageItemRequest req, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        GarageItem entity = mapper.toEntity(req, userId);
        return mapper.toResponse(garageRepo.save(entity));
    }

    @PutMapping("/api/garage-items/{id}")
    public GarageItemResponse update(@PathVariable UUID id, @Valid @RequestBody GarageItemRequest req, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        GarageItem item = garageRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!item.getUserId().equals(userId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        item.setBrandId(req.getBrandId());
        item.setModelId(req.getModelId());
        item.setYear(req.getYear());
        item.setMileage(req.getMileage());
        item.setColor(req.getColor());
        item.setVin(req.getVin());
        item.setNotes(req.getNotes());
        item.setEstimatedPrice(req.getEstimatedPrice());
        item.setCurrency(req.getCurrency());
        return mapper.toResponse(garageRepo.save(item));
    }

    @DeleteMapping("/api/garage-items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        GarageItem item = garageRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!item.getUserId().equals(userId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        garageRepo.deleteById(id);
    }
}
