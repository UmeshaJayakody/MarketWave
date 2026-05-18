package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.dto.VehicleMediaRequest;
import org.motionstack.marketwave.advertisementservice.dto.VehicleMediaResponse;
import org.motionstack.marketwave.advertisementservice.model.VehicleMedia;
import org.motionstack.marketwave.advertisementservice.repository.VehicleMediaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class VehicleMediaController {

    private final VehicleMediaRepository mediaRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/vehicle-media/ad/{adId}")
    public List<VehicleMediaResponse> getForAd(@PathVariable UUID adId) {
        return mediaRepo.findByAdIdOrderBySortOrderAsc(adId).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/vehicle-media")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleMediaResponse add(@Valid @RequestBody VehicleMediaRequest req) {
        VehicleMedia entity = mapper.toEntity(req);
        return mapper.toResponse(mediaRepo.save(entity));
    }

    @DeleteMapping("/api/vehicle-media/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        mediaRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        mediaRepo.deleteById(id);
    }
}
