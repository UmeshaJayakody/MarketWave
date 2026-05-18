package org.motionstack.marketwave.advertisementservice.dto;

import org.motionstack.marketwave.advertisementservice.model.*;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Component
public class DtoMapper {

    // VehicleAd
    public VehicleAd toEntity(VehicleAdRequest req, UUID ownerId) {
        VehicleAd e = new VehicleAd();
        e.setOwnerId(ownerId);
        e.setStoreId(req.getStoreId());
        e.setTitle(req.getTitle());
        e.setDescription(req.getDescription());
        e.setBrandId(req.getBrandId());
        e.setModelId(req.getModelId());
        e.setBodyTypeId(req.getBodyTypeId());
        e.setCategoryId(req.getCategoryId());
        e.setYear(req.getYear());
        e.setMileage(req.getMileage());
        e.setFuelType(blank(req.getFuelType()));
        e.setTransmission(blank(req.getTransmission()));
        e.setCondition(blank(req.getCondition()));
        e.setPrice(req.getPrice());
        e.setCurrency(req.getCurrency());
        e.setCountry(req.getCountry());
        e.setCity(blank(req.getCity()));
        e.setLatitude(req.getLatitude());
        e.setLongitude(req.getLongitude());
        e.setAddress(req.getAddress());
        e.setStatus(req.getStatus() != null ? req.getStatus() : "DRAFT");
        e.setIsBiddingEnabled(req.getIsBiddingEnabled() != null ? req.getIsBiddingEnabled() : false);
        e.setIsPreorderEnabled(req.getIsPreorderEnabled() != null ? req.getIsPreorderEnabled() : false);
        return e;
    }

    public VehicleAdResponse toResponse(VehicleAd e) {
        VehicleAdResponse r = new VehicleAdResponse();
        r.setId(e.getId());
        r.setOwnerId(e.getOwnerId());
        r.setStoreId(e.getStoreId());
        r.setTitle(e.getTitle());
        r.setDescription(e.getDescription());
        r.setBrandId(e.getBrandId());
        r.setModelId(e.getModelId());
        r.setBodyTypeId(e.getBodyTypeId());
        r.setCategoryId(e.getCategoryId());
        r.setYear(e.getYear());
        r.setMileage(e.getMileage());
        r.setFuelType(e.getFuelType());
        r.setTransmission(e.getTransmission());
        r.setCondition(e.getCondition());
        r.setPrice(e.getPrice());
        r.setCurrency(e.getCurrency());
        r.setCountry(e.getCountry());
        r.setCity(e.getCity());
        r.setLatitude(e.getLatitude());
        r.setLongitude(e.getLongitude());
        r.setAddress(e.getAddress());
        r.setStatus(e.getStatus());
        r.setIsBiddingEnabled(e.getIsBiddingEnabled());
        r.setIsPreorderEnabled(e.getIsPreorderEnabled());
        r.setViewCount(e.getViewCount());
        r.setCreatedAt(e.getCreatedAt());
        r.setUpdatedAt(e.getUpdatedAt());
        return r;
    }

    // VehicleBrand
    public VehicleBrand toEntity(VehicleBrandRequest req) {
        VehicleBrand e = new VehicleBrand();
        e.setName(req.getName());
        return e;
    }

    public VehicleBrandResponse toResponse(VehicleBrand e) {
        VehicleBrandResponse r = new VehicleBrandResponse();
        r.setId(e.getId());
        r.setName(e.getName());
        r.setLogoUrl(e.getLogoUrl());
        r.setCountryOfOrigin(e.getCountryOfOrigin());
        return r;
    }

    // VehicleModel
    public VehicleModel toEntity(VehicleModelRequest req) {
        VehicleModel e = new VehicleModel();
        e.setBrandId(req.getBrandId());
        e.setName(req.getName());
        return e;
    }

    public VehicleModelResponse toResponse(VehicleModel e) {
        VehicleModelResponse r = new VehicleModelResponse();
        r.setId(e.getId());
        r.setBrandId(e.getBrandId());
        r.setName(e.getName());
        return r;
    }

    // BodyType
    public BodyType toEntity(BodyTypeRequest req) {
        BodyType e = new BodyType();
        e.setName(req.getName());
        return e;
    }

    public BodyTypeResponse toResponse(BodyType e) {
        BodyTypeResponse r = new BodyTypeResponse();
        r.setId(e.getId());
        r.setName(e.getName());
        return r;
    }

    // AdCategory
    public AdCategory toEntity(AdCategoryRequest req) {
        AdCategory e = new AdCategory();
        e.setName(req.getName());
        e.setIconName(req.getIconName());
        e.setSortOrder(req.getSortOrder());
        return e;
    }

    public AdCategoryResponse toResponse(AdCategory e) {
        AdCategoryResponse r = new AdCategoryResponse();
        r.setId(e.getId());
        r.setName(e.getName());
        r.setIconName(e.getIconName());
        r.setSortOrder(e.getSortOrder());
        return r;
    }

    // Store
    public Store toEntity(StoreRequest req, UUID ownerId) {
        Store e = new Store();
        e.setOwnerId(ownerId);
        e.setName(req.getName());
        e.setDescription(req.getDescription());
        e.setPhone(req.getPhone());
        e.setWebsite(req.getWebsite());
        e.setCountry(req.getCountry());
        e.setCity(req.getCity());
        e.setLatitude(req.getLatitude());
        e.setLongitude(req.getLongitude());
        e.setAddress(req.getAddress());
        e.setStatus(req.getStatus() != null ? req.getStatus() : "ACTIVE");
        return e;
    }

    public StoreResponse toResponse(Store e) {
        StoreResponse r = new StoreResponse();
        r.setId(e.getId());
        r.setOwnerId(e.getOwnerId());
        r.setName(e.getName());
        r.setSlug(e.getSlug());
        r.setDescription(e.getDescription());
        r.setPhone(e.getPhone());
        r.setWebsite(e.getWebsite());
        r.setCountry(e.getCountry());
        r.setCity(e.getCity());
        r.setLatitude(e.getLatitude());
        r.setLongitude(e.getLongitude());
        r.setAddress(e.getAddress());
        r.setStatus(e.getStatus());
        return r;
    }

    // VehicleMedia
    public VehicleMedia toEntity(VehicleMediaRequest req) {
        VehicleMedia e = new VehicleMedia();
        e.setAdId(req.getAdId());
        e.setUrl(req.getUrl());
        e.setMediaType(req.getMediaType());
        e.setMediaView(req.getMediaView());
        e.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        return e;
    }

    public VehicleMediaResponse toResponse(VehicleMedia e) {
        VehicleMediaResponse r = new VehicleMediaResponse();
        r.setId(e.getId());
        r.setAdId(e.getAdId());
        r.setUrl(e.getUrl());
        r.setMediaType(e.getMediaType());
        r.setMediaView(e.getMediaView());
        r.setSortOrder(e.getSortOrder());
        return r;
    }

    // StoreMedia
    public StoreMedia toEntity(StoreMediaRequest req) {
        StoreMedia e = new StoreMedia();
        e.setStoreId(req.getStoreId());
        e.setUrl(req.getUrl());
        e.setMediaType(req.getMediaType());
        e.setMediaView(req.getMediaView());
        e.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        return e;
    }

    public StoreMediaResponse toResponse(StoreMedia e) {
        StoreMediaResponse r = new StoreMediaResponse();
        r.setId(e.getId());
        r.setStoreId(e.getStoreId());
        r.setUrl(e.getUrl());
        r.setMediaType(e.getMediaType());
        r.setMediaView(e.getMediaView());
        r.setSortOrder(e.getSortOrder());
        return r;
    }

    // Preorder
    public Preorder toEntity(PreorderRequest req, UUID customerId) {
        Preorder e = new Preorder();
        e.setAdId(req.getAdId());
        e.setCustomerId(customerId);
        e.setCustomerName(req.getCustomerName());
        e.setCustomerEmail(req.getCustomerEmail());
        e.setCustomerPhone(req.getCustomerPhone());
        e.setMessage(req.getMessage());
        e.setBudgetMin(req.getBudgetMin());
        e.setBudgetMax(req.getBudgetMax());
        e.setCurrency(req.getCurrency());
        e.setNote(req.getNote());
        e.setAvailableFrom(req.getAvailableFrom());
        return e;
    }

    public PreorderResponse toResponse(Preorder e) {
        PreorderResponse r = new PreorderResponse();
        r.setId(e.getId());
        r.setAdId(e.getAdId());
        r.setCustomerId(e.getCustomerId());
        r.setCustomerName(e.getCustomerName());
        r.setCustomerEmail(e.getCustomerEmail());
        r.setCustomerPhone(e.getCustomerPhone());
        r.setMessage(e.getMessage());
        r.setBudgetMin(e.getBudgetMin());
        r.setBudgetMax(e.getBudgetMax());
        r.setCurrency(e.getCurrency());
        r.setNote(e.getNote());
        r.setAvailableFrom(e.getAvailableFrom());
        r.setDepositAmount(e.getDepositAmount());
        r.setDepositCurrency(e.getDepositCurrency());
        r.setPaymentId(e.getPaymentId());
        r.setStatus(e.getStatus());
        r.setCreatedAt(e.getCreatedAt());
        r.setUpdatedAt(e.getUpdatedAt());
        return r;
    }

    // PreorderMessage
    public PreorderMessage toEntity(PreorderMessageRequest req, UUID preorderId, UUID senderUserId) {
        PreorderMessage e = new PreorderMessage();
        e.setPreorderId(preorderId);
        e.setSenderUserId(senderUserId);
        e.setMessage(req.getMessage());
        return e;
    }

    public PreorderMessageResponse toResponse(PreorderMessage e) {
        PreorderMessageResponse r = new PreorderMessageResponse();
        r.setId(e.getId());
        r.setPreorderId(e.getPreorderId());
        r.setSenderUserId(e.getSenderUserId());
        r.setMessage(e.getMessage());
        r.setCreatedAt(e.getCreatedAt());
        return r;
    }

    private static String blank(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    // BlogPost
    public BlogPost toEntity(BlogPostRequest req, UUID authorId) {
        BlogPost e = new BlogPost();
        e.setAuthorId(authorId);
        e.setTitle(req.getTitle());
        e.setSlug(req.getSlug());
        e.setExcerpt(req.getExcerpt());
        e.setContent(req.getContent());
        e.setCoverImageUrl(req.getCoverImageUrl());
        e.setStatus(req.getStatus() != null ? req.getStatus() : "DRAFT");
        return e;
    }

    public BlogPostResponse toResponse(BlogPost e) {
        return toResponse(e, Collections.emptyList());
    }

    public BlogPostResponse toResponse(BlogPost e, List<BlogTagResponse> tags) {
        BlogPostResponse r = new BlogPostResponse();
        r.setId(e.getId());
        r.setAuthorId(e.getAuthorId());
        r.setTitle(e.getTitle());
        r.setSlug(e.getSlug());
        r.setExcerpt(e.getExcerpt());
        r.setContent(e.getContent());
        r.setCoverImageUrl(e.getCoverImageUrl());
        r.setStatus(e.getStatus());
        r.setPublishedAt(e.getPublishedAt());
        r.setViews(e.getViews());
        r.setTags(tags);
        r.setCreatedAt(e.getCreatedAt());
        r.setUpdatedAt(e.getUpdatedAt());
        return r;
    }

    // BlogTag
    public BlogTag toEntity(BlogTagRequest req) {
        BlogTag e = new BlogTag();
        e.setName(req.getName());
        e.setSlug(req.getSlug() != null ? req.getSlug() : req.getName().toLowerCase().replaceAll("\\s+", "-"));
        return e;
    }

    public BlogTagResponse toResponse(BlogTag e) {
        BlogTagResponse r = new BlogTagResponse();
        r.setId(e.getId());
        r.setName(e.getName());
        r.setSlug(e.getSlug());
        return r;
    }

    // GarageItem
    public GarageItem toEntity(GarageItemRequest req, UUID userId) {
        GarageItem e = new GarageItem();
        e.setUserId(userId);
        e.setBrandId(req.getBrandId());
        e.setModelId(req.getModelId());
        e.setYear(req.getYear());
        e.setMileage(req.getMileage());
        e.setColor(req.getColor());
        e.setVin(req.getVin());
        e.setNotes(req.getNotes());
        e.setEstimatedPrice(req.getEstimatedPrice());
        e.setCurrency(req.getCurrency());
        return e;
    }

    public GarageItemResponse toResponse(GarageItem e) {
        GarageItemResponse r = new GarageItemResponse();
        r.setId(e.getId());
        r.setUserId(e.getUserId());
        r.setBrandId(e.getBrandId());
        r.setModelId(e.getModelId());
        r.setYear(e.getYear());
        r.setMileage(e.getMileage());
        r.setColor(e.getColor());
        r.setVin(e.getVin());
        r.setNotes(e.getNotes());
        r.setEstimatedPrice(e.getEstimatedPrice());
        r.setCurrency(e.getCurrency());
        r.setLastEstimatedAt(e.getLastEstimatedAt());
        r.setCreatedAt(e.getCreatedAt());
        return r;
    }

    // Payment
    public Payment toEntity(PaymentCreateRequest req, UUID userId) {
        Payment e = new Payment();
        e.setUserId(userId);
        e.setPurpose(req.getPurpose());
        e.setReferenceId(req.getReferenceId());
        e.setAmount(req.getAmount());
        e.setCurrency(req.getCurrency());
        return e;
    }

    public PaymentResponse toResponse(Payment e) {
        PaymentResponse r = new PaymentResponse();
        r.setId(e.getId());
        r.setUserId(e.getUserId());
        r.setPurpose(e.getPurpose());
        r.setReferenceId(e.getReferenceId());
        r.setAmount(e.getAmount());
        r.setCurrency(e.getCurrency());
        r.setGateway(e.getGateway());
        r.setGatewayPaymentId(e.getGatewayPaymentId());
        r.setStatus(e.getStatus());
        r.setCreatedAt(e.getCreatedAt());
        r.setUpdatedAt(e.getUpdatedAt());
        return r;
    }

    // PricingRule
    public PricingResponse toResponse(PricingRule e) {
        PricingResponse r = new PricingResponse();
        r.setId(e.getId());
        r.setCountry(e.getCountry());
        r.setCategoryId(e.getCategoryId());
        r.setMonth(e.getMonth());
        r.setBasePrice(e.getBasePrice());
        r.setExtraAdPrice(e.getExtraAdPrice());
        r.setStoreSubscriptionPrice(e.getStoreSubscriptionPrice());
        r.setCurrency(e.getCurrency());
        return r;
    }

    // StorePageConfig
    public StorePageConfig toEntity(StorePageConfigRequest req, UUID storeId) {
        StorePageConfig e = new StorePageConfig();
        e.setStoreId(storeId);
        e.setPrimaryColor(req.getPrimaryColor());
        e.setHeroText(req.getHeroText());
        e.setSections(req.getSections());
        e.setLayout(req.getLayout());
        e.setMetaTitle(req.getMetaTitle());
        e.setMetaDescription(req.getMetaDescription());
        return e;
    }

    public StorePageConfigResponse toResponse(StorePageConfig e) {
        StorePageConfigResponse r = new StorePageConfigResponse();
        r.setStoreId(e.getStoreId());
        r.setPrimaryColor(e.getPrimaryColor());
        r.setHeroText(e.getHeroText());
        r.setSections(e.getSections());
        r.setLayout(e.getLayout());
        r.setMetaTitle(e.getMetaTitle());
        r.setMetaDescription(e.getMetaDescription());
        return r;
    }
}
