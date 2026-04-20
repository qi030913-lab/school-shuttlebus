package com.example.shuttle.controller;

import com.example.shuttle.model.ApiResponse;
import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.model.RouteOverview;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.service.RouteService;
import com.example.shuttle.service.VehicleLocationService;
import com.example.shuttle.ws.VehicleWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api")
public class UserController {

    private final VehicleLocationService vehicleLocationService;
    private final RouteService routeService;
    private final VehicleWebSocketHandler vehicleWebSocketHandler;

    public UserController(VehicleLocationService vehicleLocationService,
                          RouteService routeService,
                          VehicleWebSocketHandler vehicleWebSocketHandler) {
        this.vehicleLocationService = vehicleLocationService;
        this.routeService = routeService;
        this.vehicleWebSocketHandler = vehicleWebSocketHandler;
    }

    @GetMapping("/common/routes")
    public ResponseEntity<ApiResponse<List<RouteInfo>>> getRoutes() {
        return ResponseEntity.ok(ApiResponse.ok(routeService.getRoutes()));
    }

    @GetMapping("/user/vehicles")
    public ResponseEntity<ApiResponse<List<VehicleLocation>>> getAllVehicles(@RequestParam(required = false) String routeId) {
        return ResponseEntity.ok(ApiResponse.ok(vehicleLocationService.getByRouteId(routeId)));
    }

    @GetMapping("/user/vehicles/{vehicleId}")
    public ResponseEntity<ApiResponse<VehicleLocation>> getVehicle(@PathVariable String vehicleId) {
        VehicleLocation location = vehicleLocationService.getByVehicleId(vehicleId);
        if (location == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ApiResponse<>(false, "Vehicle not found", null));
        }
        return ResponseEntity.ok(ApiResponse.ok(location));
    }

    @GetMapping("/user/overview")
    public ResponseEntity<ApiResponse<RouteOverview>> getOverview(@RequestParam String routeId) {
        RouteOverview overview = new RouteOverview();
        overview.setRoute(routeService.getRoute(routeId));
        overview.setVehicles(vehicleLocationService.getByRouteId(routeId));
        return ResponseEntity.ok(ApiResponse.ok(overview));
    }

    @GetMapping(\u0022/diagnostics/websocket\u0022)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getWebSocketDiagnostics() {
        return ResponseEntity.ok(ApiResponse.ok(vehicleWebSocketHandler.snapshotStats()));
    }
}
