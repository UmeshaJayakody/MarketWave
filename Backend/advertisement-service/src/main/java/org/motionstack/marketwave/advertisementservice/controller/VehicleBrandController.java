package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.dto.VehicleBrandRequest;
import org.motionstack.marketwave.advertisementservice.dto.VehicleBrandResponse;
import org.motionstack.marketwave.advertisementservice.model.VehicleBrand;
import org.motionstack.marketwave.advertisementservice.repository.VehicleBrandRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class VehicleBrandController {

    private final VehicleBrandRepository brandRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/brands")
    public List<VehicleBrandResponse> getAll() {
        return brandRepo.findAll().stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @GetMapping("/api/brands/{id}")
    public VehicleBrandResponse getById(@PathVariable Long id) {
        return brandRepo.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/api/admin/brands")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleBrandResponse create(@Valid @RequestBody VehicleBrandRequest req) {
        VehicleBrand entity = mapper.toEntity(req);
        return mapper.toResponse(brandRepo.save(entity));
    }

    @PutMapping("/api/admin/brands/{id}")
    public VehicleBrandResponse update(@PathVariable Long id, @Valid @RequestBody VehicleBrandRequest req) {
        VehicleBrand brand = brandRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        brand.setName(req.getName());
        return mapper.toResponse(brandRepo.save(brand));
    }

    @PatchMapping("/api/admin/brands/{id}/logo")
    public VehicleBrandResponse updateLogo(@PathVariable Long id, @RequestBody Map<String, String> body) {
        VehicleBrand brand = brandRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        brand.setLogoUrl(body.get("logoUrl"));
        return mapper.toResponse(brandRepo.save(brand));
    }

    @DeleteMapping("/api/admin/brands/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        brandRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        brandRepo.deleteById(id);
    }
}
