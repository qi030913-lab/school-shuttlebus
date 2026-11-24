package com.example.shuttle.service;

import com.example.shuttle.config.ShuttleRuntimeProperties;
import com.example.shuttle.exception.TripStateException;
import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.repository.VehicleLocationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VehicleLocationService {
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_STOPPED = "STOPPED";
    private static final String STATUS_OFFLINE = "OFFLINE";

    private final VehicleLocationRepository vehicleLocationRepository;
    private final RouteService routeService;
    private final ShuttleRuntimeProperties runtimeProperties;

    @Autowired
    public VehicleLocationService(VehicleLocationRepository vehicleLocationRepository,
                                  RouteService routeService,
                                  ShuttleRuntimeProperties runtimeProperties) {
        this.vehicleLocationRepository = vehicleLocationRepository;
        this.routeService = routeService;
        this.runtimeProperties = runtimeProperties;
    }

    public VehicleLocationService(VehicleLocationRepository vehicleLocationRepository, RouteService routeService) {
        this(vehicleLocationRepository, routeService, new ShuttleRuntimeProperties());
    }

    @Transactional
    public VehicleLocation startTrip(String vehicleId, String driverName, String routeId) {
        RouteInfo route = routeService.requireRoute(routeId);
        VehicleLocation current = getByVehicleId(vehicleId);
        Double latitude = current == null ? null : current.getLatitude();
        Double longitude = current == null ? null : current.getLongitude();
        Double speed = current != null && isRunningStatus(current.getStatus())
                ? current.getSpeed()
                : zeroSpeedIfLocationKnown(latitude, longitude);

        LocalDateTime now = LocalDateTime.now();
        vehicleLocationRepository.upsertRuntime(
                vehicleId,
                routeId,
                driverName,
                latitude,
                longitude,
                speed,
                STATUS_RUNNING
        );
        return buildVehicleLocation(
                vehicleId,
                driverName,
                routeId,
                route.getRouteName(),
                latitude,
                longitude,
                speed,
                STATUS_RUNNING,
                now
        );
    }

    @Transactional
    public VehicleLocation stopTrip(String vehicleId) {
        VehicleLocation current = getByVehicleId(vehicleId);
        if (current == null) {
            return null;
        }

        Double speed = zeroSpeedIfLocationKnown(current.getLatitude(), current.getLongitude());
        LocalDateTime now = LocalDateTime.now();

        vehicleLocationRepository.upsertRuntime(
                vehicleId,
                current.getRouteId(),
                current.getDriverName(),
                current.getLatitude(),
                current.getLongitude(),
                speed,
                STATUS_STOPPED
        );
        return buildVehicleLocation(
                vehicleId,
                current.getDriverName(),
                current.getRouteId(),
                current.getRouteName(),
                current.getLatitude(),
                current.getLongitude(),
                speed,
                STATUS_STOPPED,
                now
        );
    }

    @Transactional
    public VehicleLocation updateLocation(String vehicleId, String driverName, String routeId,
                                          Double latitude, Double longitude, Double speed) {
        RouteInfo route = routeService.requireRoute(routeId);
        LocalDateTime now = LocalDateTime.now();
        VehicleLocation vehicleLocation = buildVehicleLocation(
                vehicleId,
                driverName,
                routeId,
                route.getRouteName(),
                latitude,
                longitude,
                speed,
                STATUS_RUNNING,
                now
        );

        int updated = vehicleLocationRepository.updateLocationIfRunning(
                vehicleId,
                routeId,
                driverName,
                latitude,
                longitude,
                speed
        );
        if (updated == 0) {
            throw new TripStateException("请先开始发车后再上传位置");
        }
        vehicleLocationRepository.insertHistory(vehicleId, routeId, latitude, longitude, speed);
        return vehicleLocation;
    }

    public VehicleLocation getByVehicleId(String vehicleId) {
        return applyOfflineStatus(vehicleLocationRepository.findByVehicleId(vehicleId));
    }

    public List<VehicleLocation> getAll() {
        return applyOfflineStatus(vehicleLocationRepository.findAll());
    }

    public List<VehicleLocation> getByRouteId(String routeId) {
        if (routeId == null || routeId.isBlank()) {
            return getAll();
        }
        return applyOfflineStatus(vehicleLocationRepository.findByRouteId(routeId));
    }

    private boolean isRunningStatus(String status) {
        return STATUS_RUNNING.equalsIgnoreCase(status);
    }

    private List<VehicleLocation> applyOfflineStatus(List<VehicleLocation> locations) {
        locations.forEach(this::applyOfflineStatus);
        return locations;
    }

    private VehicleLocation applyOfflineStatus(VehicleLocation location) {
        if (location == null || !isRunningStatus(location.getStatus()) || location.getUpdateTime() == null) {
            return location;
        }
        long timeoutSeconds = Math.max(1, runtimeProperties.getVehicleOfflineSeconds());
        if (location.getUpdateTime().isBefore(LocalDateTime.now().minusSeconds(timeoutSeconds))) {
            location.setStatus(STATUS_OFFLINE);
            location.setSpeed(zeroSpeedIfLocationKnown(location.getLatitude(), location.getLongitude()));
        }
        return location;
    }

    private Double zeroSpeedIfLocationKnown(Double latitude, Double longitude) {
        return latitude == null || longitude == null ? null : 0D;
    }

    private VehicleLocation buildVehicleLocation(String vehicleId,
                                                 String driverName,
                                                 String routeId,
                                                 String routeName,
                                                 Double latitude,
                                                 Double longitude,
                                                 Double speed,
                                                 String status,
                                                 LocalDateTime updateTime) {
        VehicleLocation vehicleLocation = new VehicleLocation();
        vehicleLocation.setVehicleId(vehicleId);
        vehicleLocation.setDriverName(driverName);
        vehicleLocation.setRouteId(routeId);
        vehicleLocation.setRouteName(resolveRouteName(routeId, routeName));
        vehicleLocation.setLatitude(latitude);
        vehicleLocation.setLongitude(longitude);
        vehicleLocation.setSpeed(speed);
        vehicleLocation.setStatus(status);
        vehicleLocation.setUpdateTime(updateTime);
        return vehicleLocation;
    }

    private String resolveRouteName(String routeId, String routeName) {
        if (routeName != null && !routeName.isBlank()) {
            return routeName;
        }

        RouteInfo route = routeService.getRoute(routeId);
        return route == null ? null : route.getRouteName();
    }
}
