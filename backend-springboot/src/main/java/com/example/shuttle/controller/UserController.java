package com.example.shuttle.controller;

import com.example.shuttle.config.ShuttleSecurityProperties;
import com.example.shuttle.model.ApiResponse;
import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.model.RouteOverview;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.service.RouteService;
import com.example.shuttle.service.UserQueryService;
import com.example.shuttle.service.WebSocketDiagnosticsService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class UserController {
    private final RouteService routeService;
    private final UserQueryService userQueryService;
    private final WebSocketDiagnosticsService webSocketDiagnosticsService;
    private final ShuttleSecurityProperties shuttleSecurityProperties;

    public UserController(RouteService routeService,
                          UserQueryService userQueryService,
                          WebSocketDiagnosticsService webSocketDiagnosticsService,
                          ShuttleSecurityProperties shuttleSecurityProperties) {
        this.routeService = routeService;
        this.userQueryService = userQueryService;
        this.webSocketDiagnosticsService = webSocketDiagnosticsService;
        this.shuttleSecurityProperties = shuttleSecurityProperties;
    }

    @GetMapping("/common/routes")
    public ResponseEntity<ApiResponse<List<RouteInfo>>> getRoutes() {
        return ResponseEntity.ok(ApiResponse.ok(routeService.getRoutes()));
    }

    @GetMapping("/user/vehicles")
    public ResponseEntity<ApiResponse<List<VehicleLocation>>> getAllVehicles(@RequestParam(required = false) String routeId) {
        return ResponseEntity.ok(ApiResponse.ok(userQueryService.getVehicles(routeId)));
    }

    @GetMapping("/user/vehicles/{vehicleId}")
    public ResponseEntity<ApiResponse<VehicleLocation>> getVehicle(@PathVariable String vehicleId) {
        return ResponseEntity.ok(ApiResponse.ok(userQueryService.requireVehicle(vehicleId)));
    }

    @GetMapping("/user/overview")
    public ResponseEntity<ApiResponse<RouteOverview>> getOverview(@RequestParam String routeId) {
        return ResponseEntity.ok(ApiResponse.ok(userQueryService.getOverview(routeId)));
    }

    @GetMapping("/diagnostics/websocket")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getWebSocketDiagnostics(
            @RequestParam(required = false) String debugToken) {
        ensureDebugAccess(debugToken);
        return ResponseEntity.ok(ApiResponse.ok(webSocketDiagnosticsService.snapshotStats()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalArgument(IllegalArgumentException ex) {
        if ("Vehicle not found".equals(ex.getMessage())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ApiResponse<>(false, ex.getMessage(), null));
        }
        return ResponseEntity.badRequest()
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    private void ensureDebugAccess(String debugToken) {
        if (!shuttleSecurityProperties.isDebugEndpointsEnabled()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        String expectedToken = shuttleSecurityProperties.getDebugAccessToken();
        if (expectedToken != null && !expectedToken.isBlank() && !expectedToken.equals(debugToken)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}
