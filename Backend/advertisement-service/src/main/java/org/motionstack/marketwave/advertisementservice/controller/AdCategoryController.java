package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.AdCategoryRequest;
import org.motionstack.marketwave.advertisementservice.dto.AdCategoryResponse;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.model.AdCategory;
import org.motionstack.marketwave.advertisementservice.repository.AdCategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class AdCategoryController {

    private final AdCategoryRepository categoryRepo;
    private final DtoMapper mapper;

    @GetMapping("/api/categories")
    public List<AdCategoryResponse> getAll() {
        return categoryRepo.findAll().stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @GetMapping("/api/categories/{id}")
    public AdCategoryResponse getById(@PathVariable Long id) {
        return categoryRepo.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/api/admin/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public AdCategoryResponse create(@Valid @RequestBody AdCategoryRequest req) {
        AdCategory entity = mapper.toEntity(req);
        return mapper.toResponse(categoryRepo.save(entity));
    }

    @PutMapping("/api/admin/categories/{id}")
    public AdCategoryResponse update(@PathVariable Long id, @Valid @RequestBody AdCategoryRequest req) {
        AdCategory category = categoryRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        category.setName(req.getName());
        if (req.getIconName() != null) category.setIconName(req.getIconName());
        if (req.getSortOrder() != null) category.setSortOrder(req.getSortOrder());
        return mapper.toResponse(categoryRepo.save(category));
    }

    @PatchMapping("/api/admin/categories/{id}/icon")
    public AdCategoryResponse updateIcon(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        AdCategory category = categoryRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        category.setIconName(body.get("iconName"));
        return mapper.toResponse(categoryRepo.save(category));
    }

    @DeleteMapping("/api/admin/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        categoryRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        categoryRepo.deleteById(id);
    }
}
