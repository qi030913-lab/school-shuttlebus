package com.example.shuttle.service;

import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.repository.RouteRepository;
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
class RouteServiceTest {
    @Mock
    private RouteRepository routeRepository;

    private RouteService routeService;

    @BeforeEach
    void setUp() {
        routeService = new RouteService(routeRepository);
    }

    @Test
    void getRoutesReturnsRepositoryResults() {
        RouteInfo route = route("R1", "route-one");
        when(routeRepository.findAll()).thenReturn(List.of(route));

        List<RouteInfo> result = routeService.getRoutes();

        assertEquals(1, result.size());
        assertSame(route, result.get(0));
    }

    @Test
    void requireRouteThrowsWhenRouteIdIsBlank() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> routeService.requireRoute(" "));

        assertEquals("线路不能为空", ex.getMessage());
    }

    @Test
    void requireRouteThrowsWhenRouteDoesNotExist() {
        when(routeRepository.findByRouteId("R404")).thenReturn(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> routeService.requireRoute("R404"));

        assertEquals("线路不存在: R404", ex.getMessage());
    }

    @Test
    void requireRouteReturnsRepositoryRouteWhenPresent() {
        RouteInfo route = route("R2", "route-two");
        when(routeRepository.findByRouteId("R2")).thenReturn(route);

        RouteInfo result = routeService.requireRoute("R2");

        assertSame(route, result);
    }

    private RouteInfo route(String routeId, String routeName) {
        RouteInfo route = new RouteInfo();
        route.setRouteId(routeId);
        route.setRouteName(routeName);
        return route;
    }
}
