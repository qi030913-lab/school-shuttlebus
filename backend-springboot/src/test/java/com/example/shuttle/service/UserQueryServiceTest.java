package com.example.shuttle.service;

import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.model.RouteOverview;
import com.example.shuttle.model.VehicleLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserQueryServiceTest {
    @Mock
    private VehicleLocationService vehicleLocationService;

    @Mock
    private RouteService routeService;

    private UserQueryService userQueryService;

    @BeforeEach
    void setUp() {
        userQueryService = new UserQueryService(vehicleLocationService, routeService);
    }

    @Test
    void getVehiclesDelegatesToVehicleLocationService() {
        VehicleLocation location = vehicle("BUS-01", "R1");
        when(vehicleLocationService.getByRouteId("R1")).thenReturn(List.of(location));

        List<VehicleLocation> result = userQueryService.getVehicles("R1");

        assertEquals(1, result.size());
        assertSame(location, result.get(0));
    }

    @Test
    void requireVehicleThrowsWhenVehicleMissing() {
        when(vehicleLocationService.getByVehicleId("BUS-99")).thenReturn(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> userQueryService.requireVehicle("BUS-99"));

        assertEquals("Vehicle not found", ex.getMessage());
    }

    @Test
    void getOverviewCombinesRouteAndVehicles() {
        RouteInfo route = new RouteInfo();
        route.setRouteId("R1");
        route.setRouteName("route-one");

        VehicleLocation location = vehicle("BUS-01", "R1");

        when(routeService.getRoute("R1")).thenReturn(route);
        when(vehicleLocationService.getByRouteId("R1")).thenReturn(List.of(location));

        RouteOverview overview = userQueryService.getOverview("R1");

        assertSame(route, overview.getRoute());
        assertEquals(1, overview.getVehicles().size());
        assertSame(location, overview.getVehicles().get(0));
    }

    @Test
    void getOverviewUsesShortRouteCache() {
        RouteInfo route = new RouteInfo();
        route.setRouteId("R1");
        VehicleLocation location = vehicle("BUS-01", "R1");

        when(routeService.getRoute("R1")).thenReturn(route);
        when(vehicleLocationService.getByRouteId("R1")).thenReturn(List.of(location));

        RouteOverview first = userQueryService.getOverview("R1");
        RouteOverview second = userQueryService.getOverview("R1");

        assertSame(first, second);
        assertEquals(1, userQueryService.cachedOverviewCount());
        verify(routeService, times(1)).getRoute("R1");
        verify(vehicleLocationService, times(1)).getByRouteId("R1");
    }

    @Test
    void getOverviewSerializesConcurrentCacheMissForSameRoute() throws Exception {
        RouteInfo route = new RouteInfo();
        route.setRouteId("R1");
        VehicleLocation location = vehicle("BUS-01", "R1");
        CountDownLatch queryStarted = new CountDownLatch(1);
        CountDownLatch releaseQuery = new CountDownLatch(1);

        when(routeService.getRoute("R1")).thenAnswer(invocation -> {
            queryStarted.countDown();
            assertTrue(releaseQuery.await(2, TimeUnit.SECONDS));
            return route;
        });
        when(vehicleLocationService.getByRouteId("R1")).thenReturn(List.of(location));

        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            for (int index = 0; index < 8; index += 1) {
                executor.submit(() -> userQueryService.getOverview("R1"));
            }

            assertTrue(queryStarted.await(2, TimeUnit.SECONDS));
            releaseQuery.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS));
        } finally {
            releaseQuery.countDown();
            executor.shutdownNow();
        }

        verify(routeService, times(1)).getRoute("R1");
        verify(vehicleLocationService, times(1)).getByRouteId("R1");
    }

    @Test
    void invalidateOverviewRemovesRouteCacheEntry() {
        RouteInfo route = new RouteInfo();
        route.setRouteId("R1");
        VehicleLocation location = vehicle("BUS-01", "R1");

        when(routeService.getRoute("R1")).thenReturn(route);
        when(vehicleLocationService.getByRouteId("R1")).thenReturn(List.of(location));

        RouteOverview first = userQueryService.getOverview("R1");
        userQueryService.invalidateOverview("R1");
        RouteOverview second = userQueryService.getOverview("R1");

        assertEquals(1, userQueryService.cachedOverviewCount());
        verify(routeService, times(2)).getRoute("R1");
        verify(vehicleLocationService, times(2)).getByRouteId("R1");
        org.junit.jupiter.api.Assertions.assertNotSame(first, second);
    }

    private VehicleLocation vehicle(String vehicleId, String routeId) {
        VehicleLocation location = new VehicleLocation();
        location.setVehicleId(vehicleId);
        location.setRouteId(routeId);
        return location;
    }
}
