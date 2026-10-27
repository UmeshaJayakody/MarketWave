package com.marketwave.listing.api;

import com.marketwave.commons.security.AuthenticatedUser;
import com.marketwave.listing.application.GarageService;
import com.marketwave.listing.application.GarageService.GarageVehicleView;
import com.marketwave.listing.application.GarageService.VehicleRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** My Garage: your own vehicles and what each would sell for today. */
@RestController
@RequestMapping("/api/v1/garage")
@Tag(name = "My Garage")
public class GarageController {

    private final GarageService garage;

    public GarageController(GarageService garage) {
        this.garage = garage;
    }

    @GetMapping
    @Operation(summary = "Your vehicles with price estimates (estimateStatus says when there is none)")
    List<GarageVehicleView> list(AuthenticatedUser user) {
        return garage.list(user.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    GarageVehicleView add(AuthenticatedUser user, @RequestBody VehicleRequest request) {
        return garage.add(user.id(), request);
    }

    @GetMapping("/{id}")
    GarageVehicleView get(AuthenticatedUser user, @PathVariable UUID id) {
        return garage.get(user.id(), id);
    }

    @PutMapping("/{id}")
    GarageVehicleView change(AuthenticatedUser user, @PathVariable UUID id, @RequestBody VehicleRequest request) {
        return garage.change(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(AuthenticatedUser user, @PathVariable UUID id) {
        garage.remove(user.id(), id);
    }
}
