package com.marketwave.listing.application;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.BusinessRuleException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.listing.application.port.PriceEstimator;
import com.marketwave.listing.application.port.PriceEstimator.Estimate;
import com.marketwave.listing.application.port.PriceEstimator.EstimateResult;
import com.marketwave.listing.application.port.PriceEstimator.PriceQuestion;
import com.marketwave.listing.domain.FuelType;
import com.marketwave.listing.domain.Transmission;
import com.marketwave.listing.domain.VehicleCondition;
import com.marketwave.listing.domain.garage.GarageVehicle;
import com.marketwave.listing.domain.garage.GarageVehicleRepository;
import com.marketwave.listing.domain.taxonomy.Brand;
import com.marketwave.listing.domain.taxonomy.BrandRepository;
import com.marketwave.listing.domain.taxonomy.VehicleModel;
import com.marketwave.listing.domain.taxonomy.VehicleModelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * My Garage: the vehicles someone owns, each with what it would sell for. Estimates come from
 * search-service over HTTP, never inside a database transaction, and for a whole garage all
 * at once (one virtual thread each), so a garage of five takes as long as its slowest answer.
 */
@Service
public class GarageService {

    public static final int MAX_VEHICLES = 10;

    public enum EstimateStatus { AVAILABLE, NOT_ENOUGH_DATA, UNAVAILABLE }

    public record GarageVehicleView(UUID id, String nickname, int brandId, String brand, int modelId, String model, int year,
                                    Integer mileageKm, FuelType fuelType, Transmission transmission,
                                    VehicleCondition condition, String country, EstimateStatus estimateStatus,
                                    Estimate estimate, Instant createdAt) {
    }

    public record VehicleRequest(Integer brandId, Integer modelId, Integer year, Integer mileageKm, FuelType fuelType,
                                 Transmission transmission, VehicleCondition condition, String nickname, String country) {
    }

    private final GarageVehicleRepository vehicles;
    private final BrandRepository brands;
    private final VehicleModelRepository models;
    private final PriceEstimator estimator;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public GarageService(GarageVehicleRepository vehicles, BrandRepository brands, VehicleModelRepository models,
                         PriceEstimator estimator, PlatformTransactionManager transactionManager, Clock clock) {
        this.vehicles = vehicles;
        this.brands = brands;
        this.models = models;
        this.estimator = estimator;
        this.transactions = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public List<GarageVehicleView> list(UUID ownerId) {
        List<GarageVehicle> owned = vehicles.findByOwnerIdOrderByCreatedAt(ownerId);
        try (ExecutorService perVehicle = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<GarageVehicleView>> views = owned.stream()
                    .map(vehicle -> CompletableFuture.supplyAsync(() -> view(vehicle), perVehicle))
                    .toList();
            return views.stream().map(CompletableFuture::join).toList();
        }
    }

    public GarageVehicleView add(UUID ownerId, VehicleRequest request) {
        GarageVehicle.Details details = details(request);
        GarageVehicle saved = transactions.execute(status -> {
            if (vehicles.countByOwnerId(ownerId) >= MAX_VEHICLES) {
                throw new BusinessRuleException("GARAGE_FULL", "My Garage holds up to " + MAX_VEHICLES + " vehicles");
            }
            return vehicles.save(new GarageVehicle(ownerId, details));
        });
        return view(saved);
    }

    public GarageVehicleView change(UUID ownerId, UUID id, VehicleRequest request) {
        GarageVehicle.Details details = details(request);
        GarageVehicle changed = transactions.execute(status -> {
            GarageVehicle vehicle = owned(ownerId, id);
            vehicle.change(details);
            return vehicle;
        });
        return view(changed);
    }

    public void remove(UUID ownerId, UUID id) {
        transactions.executeWithoutResult(status -> vehicles.delete(owned(ownerId, id)));
    }

    public GarageVehicleView get(UUID ownerId, UUID id) {
        return view(owned(ownerId, id));
    }

    private GarageVehicle owned(UUID ownerId, UUID id) {
        return vehicles.findById(id).filter(vehicle -> vehicle.isOwnedBy(ownerId))
                .orElseThrow(() -> new NotFoundException("Garage vehicle", id));
    }

    private GarageVehicle.Details details(VehicleRequest request) {
        if (request.brandId() == null || request.modelId() == null || request.year() == null) {
            throw new BadRequestException("INVALID_VEHICLE", "Choose the make, model and year");
        }
        VehicleModel model = models.findById(request.modelId())
                .filter(found -> found.getBrandId().equals(request.brandId()))
                .orElseThrow(() -> new BadRequestException("INVALID_MODEL", "Choose a model of that make"));
        int nextYear = clock.instant().atOffset(ZoneOffset.UTC).getYear() + 1;
        if (request.year() < 1950 || request.year() > nextYear) {
            throw new BadRequestException("INVALID_YEAR", "Give a year between 1950 and " + nextYear);
        }
        String country = request.country() == null || request.country().isBlank() ? "LK"
                : request.country().strip().toUpperCase(Locale.ROOT);
        return new GarageVehicle.Details(model.getBrandId(), model.getId(), request.year(), request.mileageKm(),
                request.fuelType(), request.transmission(), request.condition(), request.nickname(), country);
    }

    private GarageVehicleView view(GarageVehicle vehicle) {
        Brand brand = brands.findById(vehicle.getBrandId()).orElseThrow();
        VehicleModel model = models.findById(vehicle.getModelId()).orElseThrow();
        EstimateResult result = estimator.estimate(new PriceQuestion(vehicle.getCountry(), brand.getSlug(), model.getSlug(),
                vehicle.getYear(), vehicle.getMileageKm(), vehicle.getFuelType() == null ? null : vehicle.getFuelType().name()));
        EstimateStatus status = switch (result) {
            case EstimateResult.Available available -> EstimateStatus.AVAILABLE;
            case EstimateResult.NotEnoughData none -> EstimateStatus.NOT_ENOUGH_DATA;
            case EstimateResult.Unavailable down -> EstimateStatus.UNAVAILABLE;
        };
        Estimate estimate = result instanceof EstimateResult.Available(Estimate value) ? value : null;
        return new GarageVehicleView(vehicle.getId(), vehicle.getNickname(), brand.getId(), brand.getName(), model.getId(),
                model.getName(), vehicle.getYear(), vehicle.getMileageKm(), vehicle.getFuelType(), vehicle.getTransmission(),
                vehicle.getCondition(), vehicle.getCountry(), status, estimate, vehicle.getCreatedAt());
    }
}
