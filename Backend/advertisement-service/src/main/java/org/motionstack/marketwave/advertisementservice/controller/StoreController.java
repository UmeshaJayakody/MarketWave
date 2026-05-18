package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.*;
import org.motionstack.marketwave.advertisementservice.model.Store;
import org.motionstack.marketwave.advertisementservice.model.StoreMedia;
import org.motionstack.marketwave.advertisementservice.model.StorePageConfig;
import org.motionstack.marketwave.advertisementservice.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class StoreController {

    private final StoreRepository storeRepo;
    private final StoreMediaRepository storeMediaRepo;
    private final StorePageConfigRepository pageConfigRepo;
    private final VehicleAdRepository adRepo;
    private final DtoMapper mapper;

    // ── Public Search ────────────────────────────────────────────────────────

    @GetMapping("/api/stores")
    public Page<StoreResponse> search(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String q) {
        return storeRepo.search(q != null ? q : "", PageRequest.of(page, size, Sort.by("name").ascending()))
                .map(this::enrichResponse);
    }

    @GetMapping("/api/stores/slug/{slug}")
    public StoreResponse getBySlug(@PathVariable String slug) {
        return storeRepo.findBySlug(slug)
                .map(this::enrichResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/api/stores/{id}")
    public StoreResponse getById(@PathVariable UUID id) {
        return storeRepo.findById(id)
                .map(this::enrichResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/api/stores/{id}/ads")
    public Page<VehicleAdResponse> getStoreAds(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adRepo.findByStoreId(id,
                PageRequest.of(page, size, Sort.by("createdAt").descending()))
                .map(mapper::toResponse);
    }

    // ── My Store ────────────────────────────────────────────────────────────

    @GetMapping("/api/stores/my")
    public StoreResponse getMyStore(Authentication auth) {
        UUID ownerId = UUID.fromString(auth.getName());
        return storeRepo.findByOwnerId(ownerId)
                .map(this::enrichResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    // ── CRUD ─────────────────────────────────────────────────────────────────

    @PostMapping("/api/stores")
    @ResponseStatus(HttpStatus.CREATED)
    public StoreResponse create(@Valid @RequestBody StoreRequest req, Authentication auth) {
        UUID ownerId = UUID.fromString(auth.getName());
        Store entity = mapper.toEntity(req, ownerId);
        entity.setSlug(generateSlug(req.getName()));
        return enrichResponse(storeRepo.save(entity));
    }

    @PutMapping("/api/stores/{id}")
    public StoreResponse update(@PathVariable UUID id,
                                @Valid @RequestBody StoreRequest req,
                                Authentication auth) {
        Store store = storeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(store.getOwnerId(), auth);

        store.setName(req.getName());
        store.setDescription(req.getDescription());
        store.setPhone(req.getPhone());
        store.setWebsite(req.getWebsite());
        store.setCountry(req.getCountry());
        store.setCity(req.getCity());
        store.setLatitude(req.getLatitude());
        store.setLongitude(req.getLongitude());
        store.setAddress(req.getAddress());
        return enrichResponse(storeRepo.save(store));
    }

    @DeleteMapping("/api/stores/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, Authentication auth) {
        Store store = storeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(store.getOwnerId(), auth);
        storeMediaRepo.deleteByStoreId(id);
        pageConfigRepo.findByStoreId(id).ifPresent(pageConfigRepo::delete);
        storeRepo.delete(store);
    }

    // ── Media ────────────────────────────────────────────────────────────────

    @GetMapping("/api/stores/{id}/media")
    public List<StoreMediaResponse> getMedia(@PathVariable UUID id) {
        return storeMediaRepo.findByStoreIdOrderBySortOrderAsc(id).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/stores/{id}/media")
    @ResponseStatus(HttpStatus.CREATED)
    public StoreMediaResponse addMedia(@PathVariable UUID id,
                                       @Valid @RequestBody StoreMediaRequest req,
                                       Authentication auth) {
        Store store = storeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(store.getOwnerId(), auth);
        req.setStoreId(id);
        StoreMedia entity = mapper.toEntity(req);
        return mapper.toResponse(storeMediaRepo.save(entity));
    }

    @DeleteMapping("/api/stores/{id}/media/{mediaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMedia(@PathVariable UUID id, @PathVariable UUID mediaId, Authentication auth) {
        Store store = storeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(store.getOwnerId(), auth);
        storeMediaRepo.findById(mediaId).ifPresent(storeMediaRepo::delete);
    }

    // ── Page Config ──────────────────────────────────────────────────────────

    @GetMapping("/api/stores/{id}/page-config")
    public StorePageConfigResponse getPageConfig(@PathVariable UUID id) {
        return pageConfigRepo.findByStoreId(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/api/stores/{id}/page-config")
    public StorePageConfigResponse upsertPageConfig(@PathVariable UUID id,
                                                     @Valid @RequestBody StorePageConfigRequest req,
                                                     Authentication auth) {
        Store store = storeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(store.getOwnerId(), auth);

        StorePageConfig config = pageConfigRepo.findByStoreId(id)
                .orElseGet(() -> {
                    StorePageConfig c = new StorePageConfig();
                    c.setStoreId(id);
                    return c;
                });
        config.setPrimaryColor(req.getPrimaryColor());
        config.setHeroText(req.getHeroText());
        config.setSections(req.getSections());
        config.setLayout(req.getLayout());
        config.setMetaTitle(req.getMetaTitle());
        config.setMetaDescription(req.getMetaDescription());
        return mapper.toResponse(pageConfigRepo.save(config));
    }

    // ── Admin ─────────────────────────────────────────────────────────────────

    @GetMapping("/api/admin/stores")
    public Page<StoreResponse> adminSearch(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String q) {
        return storeRepo.search(q != null ? q : "", PageRequest.of(page, size, Sort.by("name").ascending()))
                .map(this::enrichResponse);
    }

    @PatchMapping("/api/admin/stores/{id}")
    public StoreResponse adminUpdate(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        Store store = storeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (body.containsKey("status")) store.setStatus(body.get("status"));
        return enrichResponse(storeRepo.save(store));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private StoreResponse enrichResponse(Store store) {
        StoreResponse r = mapper.toResponse(store);
        r.setMedia(storeMediaRepo.findByStoreIdOrderBySortOrderAsc(store.getId()).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList()));
        return r;
    }

    private String generateSlug(String name) {
        String base = name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        String slug = base;
        int i = 1;
        while (storeRepo.existsBySlug(slug)) {
            slug = base + "-" + i++;
        }
        return slug;
    }

    private void checkOwner(UUID ownerId, Authentication auth) {
        String role = auth.getAuthorities().stream()
                .map(a -> a.getAuthority()).findFirst().orElse("");
        if (!auth.getName().equals(ownerId.toString()) && !role.equals("ROLE_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}
