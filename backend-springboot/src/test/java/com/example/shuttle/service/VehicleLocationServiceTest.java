package com.example.shuttle.service;

import com.example.shuttle.exception.TripStateException;
import com.example.shuttle.config.ShuttleRuntimeProperties;
import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.repository.VehicleLocationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleLocationServiceTest {

    @Mock
    private VehicleLocationRepository vehicleLocationRepository;

    @Mock
    private RouteService routeService;

    private VehicleLocationService service;

    @BeforeEach
    void setUp() {
        service = new VehicleLocationService(vehicleLocationRepository, routeService);
    }

    @Test
    void startTripKeepsKnownLocationAndResetsSpeedToZeroWhenVehicleWasStopped() {
        String vehicleId = "BUS-01";
        VehicleLocation current = vehicle(vehicleId, "driver-a", "R1", 36.111111, 117.222222, 12.5, "STOPPED");
        RouteInfo route = route("R1", "route-one");

        when(routeService.requireRoute("R1")).thenReturn(route);
        when(vehicleLocationRepository.findByVehicleId(vehicleId)).thenReturn(current);

        VehicleLocation result = service.startTrip(vehicleId, "driver-a", "R1");

        assertEquals("RUNNING", result.getStatus());
        assertEquals(0.0, result.getSpeed());
        verify(vehicleLocationRepository).upsertRuntime(
                eq(vehicleId),
                eq("R1"),
                eq("driver-a"),
                eq(36.111111),
                eq(117.222222),
                eq(0.0),
                eq("RUNNING")
        );
    }

    @Test
    void stopTripReturnsNullWhenVehicleDoesNotExist() {
        when(vehicleLocationRepository.findByVehicleId("BUS-99")).thenReturn(null);

        VehicleLocation result = service.stopTrip("BUS-99");

        assertNull(result);
        verify(vehicleLocationRepository, never()).upsertRuntime(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void updateLocationThrowsWhenTripHasNotStarted() {
        when(routeService.requireRoute("R1")).thenReturn(route("R1", "route-one"));
        when(vehicleLocationRepository.updateLocationIfRunning(
                eq("BUS-01"), eq("R1"), eq("driver-a"), eq(36.123456), eq(117.123456), eq(8.0)
        )).thenReturn(0);

        assertThrows(TripStateException.class,
                () -> service.updateLocation("BUS-01", "driver-a", "R1", 36.123456, 117.123456, 8.0));
    }

    @Test
    void updateLocationWritesRuntimeAndHistoryWhenTripIsRunning() {
        String vehicleId = "BUS-02";
        RouteInfo route = route("R2", "route-two");

        when(routeService.requireRoute("R2")).thenReturn(route);
        when(vehicleLocationRepository.updateLocationIfRunning(
                eq(vehicleId), eq("R2"), eq("driver-b"), eq(36.234567), eq(117.345678), eq(8.5)
        )).thenReturn(1);

        VehicleLocation result = service.updateLocation(vehicleId, "driver-b", "R2", 36.234567, 117.345678, 8.5);

        assertEquals("RUNNING", result.getStatus());
        assertEquals(36.234567, result.getLatitude());
        assertEquals(117.345678, result.getLongitude());
        verify(vehicleLocationRepository).updateLocationIfRunning(
                eq(vehicleId),
                eq("R2"),
                eq("driver-b"),
                eq(36.234567),
                eq(117.345678),
                eq(8.5)
        );
        verify(vehicleLocationRepository).insertHistory(
                eq(vehicleId),
                eq("R2"),
                eq(36.234567),
                eq(117.345678),
                eq(8.5)
        );
        verify(vehicleLocationRepository, never()).findByVehicleId(vehicleId);
    }

    @Test
    void startTripThrowsWhenRouteDoesNotExist() {
        when(routeService.requireRoute("R404")).thenThrow(new IllegalArgumentException("线路不存在: R404"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.startTrip("BUS-01", "driver-a", "R404"));

        assertEquals("线路不存在: R404", ex.getMessage());
        verify(vehicleLocationRepository, never()).upsertRuntime(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void updateLocationThrowsWhenRouteDoesNotExist() {
        when(routeService.requireRoute("R404")).thenThrow(new IllegalArgumentException("线路不存在: R404"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.updateLocation("BUS-01", "driver-a", "R404", 36.123456, 117.123456, 8.0));

        assertEquals("线路不存在: R404", ex.getMessage());
        verify(vehicleLocationRepository, never()).upsertRuntime(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void getByVehicleIdMarksStaleRunningVehicleOffline() {
        VehicleLocation stale = vehicle("BUS-STALE", "driver-a", "R1", 36.1, 117.2, 8.0, "RUNNING");
        stale.setUpdateTime(LocalDateTime.now().minusSeconds(120));
        when(vehicleLocationRepository.findByVehicleId("BUS-STALE")).thenReturn(stale);

        ShuttleRuntimeProperties properties = new ShuttleRuntimeProperties();
        properties.setVehicleOfflineSeconds(60);
        service = new VehicleLocationService(vehicleLocationRepository, routeService, properties);

        VehicleLocation result = service.getByVehicleId("BUS-STALE");

        assertEquals("OFFLINE", result.getStatus());
        assertEquals(0.0, result.getSpeed());
    }

    private VehicleLocation vehicle(String vehicleId, String driverName, String routeId,
                                    Double latitude, Double longitude, Double speed, String status) {
        VehicleLocation location = new VehicleLocation();
        location.setVehicleId(vehicleId);
        location.setDriverName(driverName);
        location.setRouteId(routeId);
        location.setLatitude(latitude);
        location.setLongitude(longitude);
        location.setSpeed(speed);
        location.setStatus(status);
        return location;
    }

    private RouteInfo route(String routeId, String routeName) {
        RouteInfo route = new RouteInfo();
        route.setRouteId(routeId);
        route.setRouteName(routeName);
        return route;
    }
}
