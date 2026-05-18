package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.dto.VehicleModelRequest;
import org.motionstack.marketwave.advertisementservice.dto.VehicleModelResponse;
import org.motionstack.marketwave.advertisementservice.model.VehicleModel;
import org.motionstack.marketwave.advertisementservice.repository.VehicleModelRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class VehicleModelController {

    private final VehicleModelRepository modelRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/models")
    public List<VehicleModelResponse> getAll(@RequestParam(required = false) Long brandId) {
        if (brandId != null) {
            return modelRepo.findByBrandId(brandId).stream()
                    .map(mapper::toResponse)
                    .collect(Collectors.toList());
        }
        return modelRepo.findAll().stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @GetMapping("/api/models/{id}")
    public VehicleModelResponse getById(@PathVariable Long id) {
        return modelRepo.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/api/admin/models")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleModelResponse create(@Valid @RequestBody VehicleModelRequest req) {
        VehicleModel entity = mapper.toEntity(req);
        return mapper.toResponse(modelRepo.save(entity));
    }

    @PutMapping("/api/admin/models/{id}")
    public VehicleModelResponse update(@PathVariable Long id, @Valid @RequestBody VehicleModelRequest req) {
        VehicleModel model = modelRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.setBrandId(req.getBrandId());
        model.setName(req.getName());
        return mapper.toResponse(modelRepo.save(model));
    }

    @DeleteMapping("/api/admin/models/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        modelRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        modelRepo.deleteById(id);
    }
}
