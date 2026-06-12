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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    private VehicleLocation vehicle(String vehicleId, String routeId) {
        VehicleLocation location = new VehicleLocation();
        location.setVehicleId(vehicleId);
        location.setRouteId(routeId);
        return location;
    }
}
