package com.example.shuttle.service;

import com.example.shuttle.model.RouteOverview;
import com.example.shuttle.model.VehicleLocation;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class UserQueryService {
    private static final String VEHICLE_NOT_FOUND_MESSAGE = "Vehicle not found";
    private static final long OVERVIEW_CACHE_TTL_NANOS = 1_000_000_000L;

    private final VehicleLocationService vehicleLocationService;
    private final RouteService routeService;
    private final Map<String, CachedOverview> overviewCache = new ConcurrentHashMap<>();
    private final Map<String, Object> overviewLocks = new ConcurrentHashMap<>();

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
        String cacheKey = normalizeRouteId(routeId);
        long now = System.nanoTime();
        CachedOverview cached = overviewCache.get(cacheKey);
        if (cached != null && cached.expiresAtNanos() > now) {
            return cached.overview();
        }

        Object lock = overviewLocks.computeIfAbsent(cacheKey, ignored -> new Object());
        synchronized (lock) {
            now = System.nanoTime();
            cached = overviewCache.get(cacheKey);
            if (cached != null && cached.expiresAtNanos() > now) {
                return cached.overview();
            }

            RouteOverview overview = new RouteOverview();
            overview.setRoute(routeService.getRoute(routeId));
            overview.setVehicles(vehicleLocationService.getByRouteId(routeId));
            overviewCache.put(cacheKey, new CachedOverview(overview, now + OVERVIEW_CACHE_TTL_NANOS));
            return overview;
        }
    }

    public void invalidateOverview(String routeId) {
        String cacheKey = normalizeRouteId(routeId);
        overviewCache.remove(cacheKey);
        overviewLocks.remove(cacheKey);
    }

    int cachedOverviewCount() {
        return overviewCache.size();
    }

    private String normalizeRouteId(String routeId) {
        return routeId == null ? "" : routeId;
    }

    private record CachedOverview(RouteOverview overview, long expiresAtNanos) {
    }
}
