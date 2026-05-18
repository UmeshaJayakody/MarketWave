package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.BodyTypeRequest;
import org.motionstack.marketwave.advertisementservice.dto.BodyTypeResponse;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.model.BodyType;
import org.motionstack.marketwave.advertisementservice.repository.BodyTypeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class BodyTypeController {

    private final BodyTypeRepository bodyTypeRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/body-types")
    public List<BodyTypeResponse> getAll() {
        return bodyTypeRepo.findAll().stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @GetMapping("/api/body-types/{id}")
    public BodyTypeResponse getById(@PathVariable Long id) {
        return bodyTypeRepo.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/api/admin/body-types")
    @ResponseStatus(HttpStatus.CREATED)
    public BodyTypeResponse create(@Valid @RequestBody BodyTypeRequest req) {
        BodyType entity = mapper.toEntity(req);
        return mapper.toResponse(bodyTypeRepo.save(entity));
    }

    @PutMapping("/api/admin/body-types/{id}")
    public BodyTypeResponse update(@PathVariable Long id, @Valid @RequestBody BodyTypeRequest req) {
        BodyType bodyType = bodyTypeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        bodyType.setName(req.getName());
        return mapper.toResponse(bodyTypeRepo.save(bodyType));
    }

    @DeleteMapping("/api/admin/body-types/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        bodyTypeRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        bodyTypeRepo.deleteById(id);
    }
}
