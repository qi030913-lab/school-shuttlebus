package com.example.shuttle.service;

import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.repository.RouteRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RouteService {
    private static final String ROUTE_REQUIRED_MESSAGE = "\u7ebf\u8def\u4e0d\u80fd\u4e3a\u7a7a";
    private static final String ROUTE_NOT_FOUND_PREFIX = "\u7ebf\u8def\u4e0d\u5b58\u5728: ";

    private final RouteRepository routeRepository;
    private final Map<String, RouteInfo> routeCache = new ConcurrentHashMap<>();

    public RouteService(RouteRepository routeRepository) {
        this.routeRepository = routeRepository;
    }

    public List<RouteInfo> getRoutes() {
        List<RouteInfo> routes = routeRepository.findAll();
        for (RouteInfo route : routes) {
            if (route.getRouteId() != null) {
                routeCache.put(route.getRouteId(), route);
            }
        }
        return routes;
    }

    public RouteInfo getRoute(String routeId) {
        if (routeId == null || routeId.isBlank()) {
            return null;
        }
        return routeCache.computeIfAbsent(routeId, routeRepository::findByRouteId);
    }

    public RouteInfo requireRoute(String routeId) {
        if (routeId == null || routeId.isBlank()) {
            throw new IllegalArgumentException(ROUTE_REQUIRED_MESSAGE);
        }

        RouteInfo route = getRoute(routeId);
        if (route == null) {
            throw new IllegalArgumentException(ROUTE_NOT_FOUND_PREFIX + routeId);
        }
        return route;
    }
}
