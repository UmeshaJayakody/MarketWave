package org.motionstack.marketwave.advertisementservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.motionstack.marketwave.advertisementservice.dto.DtoMapper;
import org.motionstack.marketwave.advertisementservice.dto.VehicleAdRequest;
import org.motionstack.marketwave.advertisementservice.dto.VehicleAdResponse;
import org.motionstack.marketwave.advertisementservice.dto.VehicleMediaRequest;
import org.motionstack.marketwave.advertisementservice.dto.VehicleMediaResponse;
import org.motionstack.marketwave.advertisementservice.model.VehicleAd;
import org.motionstack.marketwave.advertisementservice.repository.VehicleAdLikeRepository;
import org.motionstack.marketwave.advertisementservice.repository.VehicleAdRepository;
import org.motionstack.marketwave.advertisementservice.repository.VehicleMediaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class VehicleAdController {

    private final VehicleAdRepository adRepo;
    private final VehicleMediaRepository mediaRepo;
    private final VehicleAdLikeRepository likeRepo;
    private final DtoMapper mapper;

    // ── Search ──────────────────────────────────────────────────────────────

    @GetMapping("/api/ads/search")
    public Page<VehicleAdResponse> search(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "desc") String dir,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) Long modelId,
            @RequestParam(required = false) String condition,
            @RequestParam(required = false) String fuelType,
            @RequestParam(required = false) String transmission,
            @RequestParam(required = false) Integer yearMin,
            @RequestParam(required = false) Integer yearMax,
            @RequestParam(required = false) BigDecimal priceMin,
            @RequestParam(required = false) BigDecimal priceMax,
            @RequestParam(required = false) String q) {

        Sort sortObj = dir.equalsIgnoreCase("asc")
                ? Sort.by(sort).ascending()
                : Sort.by(sort).descending();
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), sortObj);

        return adRepo.search(
                status != null ? status : "ACTIVE",
                country, categoryId, brandId, modelId,
                condition, fuelType, transmission,
                yearMin, yearMax, priceMin, priceMax,
                q != null ? q : "",
                pageable
        ).map(ad -> enrichResponse(mapper.toResponse(ad)));
    }

    @GetMapping("/api/ads/featured")
    public List<VehicleAdResponse> getFeatured() {
        return adRepo.findTop12ByStatusOrderByCreatedAtDesc("ACTIVE")
                .stream()
                .map(ad -> enrichResponse(mapper.toResponse(ad)))
                .collect(Collectors.toList());
    }

    // ── CRUD ────────────────────────────────────────────────────────────────

    @GetMapping("/api/ads/{id}")
    public VehicleAdResponse getById(@PathVariable UUID id) {
        VehicleAd ad = adRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        // Increment view count
        ad.setViewCount(ad.getViewCount() == null ? 1 : ad.getViewCount() + 1);
        adRepo.save(ad);
        return enrichResponse(mapper.toResponse(ad));
    }

    @PostMapping("/api/ads")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleAdResponse create(@Valid @RequestBody VehicleAdRequest req, Authentication auth) {
        UUID ownerId = UUID.fromString(auth.getName());
        VehicleAd entity = mapper.toEntity(req, ownerId);
        entity.setStatus("PENDING");
        return enrichResponse(mapper.toResponse(adRepo.save(entity)));
    }

    @PutMapping("/api/ads/{id}")
    public VehicleAdResponse update(@PathVariable UUID id,
                                    @Valid @RequestBody VehicleAdRequest req,
                                    Authentication auth) {
        VehicleAd ad = adRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(ad.getOwnerId(), auth);

        ad.setStoreId(req.getStoreId());
        ad.setTitle(req.getTitle());
        ad.setDescription(req.getDescription());
        ad.setBrandId(req.getBrandId());
        ad.setModelId(req.getModelId());
        ad.setBodyTypeId(req.getBodyTypeId());
        ad.setCategoryId(req.getCategoryId());
        ad.setYear(req.getYear());
        ad.setMileage(req.getMileage());
        ad.setFuelType(blankToNull(req.getFuelType()));
        ad.setTransmission(blankToNull(req.getTransmission()));
        ad.setCondition(blankToNull(req.getCondition()));
        ad.setPrice(req.getPrice());
        ad.setCurrency(req.getCurrency());
        ad.setCountry(req.getCountry());
        ad.setCity(blankToNull(req.getCity()));
        ad.setLatitude(req.getLatitude());
        ad.setLongitude(req.getLongitude());
        ad.setAddress(req.getAddress());
        ad.setIsBiddingEnabled(req.getIsBiddingEnabled());
        ad.setIsPreorderEnabled(req.getIsPreorderEnabled());
        return enrichResponse(mapper.toResponse(adRepo.save(ad)));
    }

    @PatchMapping("/api/ads/{id}/status")
    public VehicleAdResponse updateStatus(@PathVariable UUID id,
                                          @RequestBody Map<String, String> body,
                                          Authentication auth) {
        VehicleAd ad = adRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(ad.getOwnerId(), auth);
        ad.setStatus(body.get("status"));
        return enrichResponse(mapper.toResponse(adRepo.save(ad)));
    }

    @DeleteMapping("/api/ads/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, Authentication auth) {
        VehicleAd ad = adRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        checkOwner(ad.getOwnerId(), auth);
        mediaRepo.deleteByAdId(id);
        adRepo.delete(ad);
    }

    // ── By Store ────────────────────────────────────────────────────────────

    @GetMapping("/api/ads/store/{storeId}")
    public Page<VehicleAdResponse> getByStore(@PathVariable UUID storeId,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return adRepo.findByStoreId(storeId, PageRequest.of(page, size, Sort.by("createdAt").descending()))
                .map(ad -> enrichResponse(mapper.toResponse(ad)));
    }

    // ── My Ads ──────────────────────────────────────────────────────────────

    @GetMapping("/api/ads/my")
    public Page<VehicleAdResponse> getMyAds(@RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            Authentication auth) {
        UUID ownerId = UUID.fromString(auth.getName());
        return adRepo.findByOwnerId(ownerId, PageRequest.of(page, size, Sort.by("createdAt").descending()))
                .map(ad -> enrichResponse(mapper.toResponse(ad)));
    }

    // ── Likes ────────────────────────────────────────────────────────────────

    @GetMapping("/api/ads/liked")
    public List<VehicleAdResponse> getLikedAds(Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        List<UUID> adIds = likeRepo.findByUserId(userId).stream()
                .map(like -> like.getAdId())
                .collect(Collectors.toList());
        if (adIds.isEmpty()) return List.of();
        return adRepo.findAllById(adIds).stream()
                .map(ad -> enrichResponse(mapper.toResponse(ad)))
                .collect(Collectors.toList());
    }

    @GetMapping("/api/ads/{id}/like")
    public Map<String, Object> getLikeStatus(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        boolean liked = likeRepo.existsByUserIdAndAdId(userId, id);
        long count = likeRepo.countByAdId(id);
        return Map.of("liked", liked, "count", count);
    }

    @PostMapping("/api/ads/{id}/like")
    public Map<String, Object> like(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        if (!likeRepo.existsByUserIdAndAdId(userId, id)) {
            var like = new org.motionstack.marketwave.advertisementservice.model.VehicleAdLike();
            like.setUserId(userId);
            like.setAdId(id);
            likeRepo.save(like);
        }
        return Map.of("liked", true, "count", likeRepo.countByAdId(id));
    }

    @DeleteMapping("/api/ads/{id}/like")
    public Map<String, Object> unlike(@PathVariable UUID id, Authentication auth) {
        UUID userId = UUID.fromString(auth.getName());
        likeRepo.findByUserIdAndAdId(userId, id).ifPresent(likeRepo::delete);
        return Map.of("liked", false, "count", likeRepo.countByAdId(id));
    }

    // ── Admin ────────────────────────────────────────────────────────────────

    @GetMapping("/api/admin/ads")
    public Page<VehicleAdResponse> adminSearch(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String q) {
        return adRepo.search(status, null, null, null, null, null, null, null,
                null, null, null, null, q != null ? q : "",
                PageRequest.of(page, size, Sort.by("createdAt").descending()))
                .map(ad -> enrichResponse(mapper.toResponse(ad)));
    }

    @PatchMapping("/api/admin/ads/{id}")
    public VehicleAdResponse adminUpdate(@PathVariable UUID id,
                                         @RequestBody Map<String, String> body) {
        VehicleAd ad = adRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (body.containsKey("status")) ad.setStatus(body.get("status"));
        return enrichResponse(mapper.toResponse(adRepo.save(ad)));
    }

    // ── Media ────────────────────────────────────────────────────────────────

    @GetMapping("/api/ads/{id}/media")
    public List<VehicleMediaResponse> getMedia(@PathVariable UUID id) {
        return mediaRepo.findByAdIdOrderBySortOrderAsc(id).stream()
                .map(mapper::toResponse)
                .collect(Collectors.toList());
    }

    @PostMapping("/api/ads/{id}/media")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleMediaResponse addMedia(@PathVariable UUID id,
                                         @Valid @RequestBody VehicleMediaRequest req,
                                         Authentication auth) {
        adRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        req.setAdId(id);
        var media = mapper.toEntity(req);
        return mapper.toResponse(mediaRepo.save(media));
    }

    @DeleteMapping("/api/ads/{id}/media/{mediaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMedia(@PathVariable UUID id, @PathVariable UUID mediaId, Authentication auth) {
        mediaRepo.findById(mediaId).ifPresent(mediaRepo::delete);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private VehicleAdResponse enrichResponse(VehicleAdResponse r) {
        if (r.getId() != null) {
            var media = mediaRepo.findByAdIdOrderBySortOrderAsc(r.getId()).stream()
                    .map(mapper::toResponse)
                    .collect(Collectors.toList());
            r.setMedia(media);
            r.setLikeCount(likeRepo.countByAdId(r.getId()));
        }
        return r;
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    private void checkOwner(UUID ownerId, Authentication auth) {
        String role = auth.getAuthorities().stream()
                .map(a -> a.getAuthority()).findFirst().orElse("");
        if (!auth.getName().equals(ownerId.toString()) && !role.equals("ROLE_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}
