package com.example.shuttle.service;

import com.example.shuttle.model.RouteOverview;
import com.example.shuttle.model.VehicleLocation;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserQueryService {
    private static final String VEHICLE_NOT_FOUND_MESSAGE = "Vehicle not found";

    private final VehicleLocationService vehicleLocationService;
    private final RouteService routeService;

    public UserQueryService(VehicleLocationService vehicleLocationService, RouteService routeService) {
        this.vehicleLocationService = vehicleLocationService;
        this.routeService = routeService;
    }

    public List<VehicleLocation> getVehicles(String routeId) {
        return vehicleLocationService.getByRouteId(routeId);
    }

    public VehicleLocation requireVehicle(String vehicleId) {
        VehicleLocation location = vehicleLocationService.getByVehicleId(vehicleId);
        if (location == null) {
            throw new IllegalArgumentException(VEHICLE_NOT_FOUND_MESSAGE);
        }
        return location;
    }

    public RouteOverview getOverview(String routeId) {
        RouteOverview overview = new RouteOverview();
        overview.setRoute(routeService.getRoute(routeId));
        overview.setVehicles(vehicleLocationService.getByRouteId(routeId));
        return overview;
    }
}
