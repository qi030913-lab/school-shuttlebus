package com.example.shuttle.service;

import com.example.shuttle.ws.VehicleWebSocketHandler;
import com.example.shuttle.ws.WebSocketHandshakeDiagnostics;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class WebSocketDiagnosticsService {
    private final VehicleWebSocketHandler vehicleWebSocketHandler;
    private final WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics;
    private final TomcatDiagnosticsService tomcatDiagnosticsService;
    private final DriverLoginDiagnosticsService driverLoginDiagnosticsService;

    public WebSocketDiagnosticsService(VehicleWebSocketHandler vehicleWebSocketHandler,
                                       WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics,
                                       TomcatDiagnosticsService tomcatDiagnosticsService,
                                       DriverLoginDiagnosticsService driverLoginDiagnosticsService) {
        this.vehicleWebSocketHandler = vehicleWebSocketHandler;
        this.webSocketHandshakeDiagnostics = webSocketHandshakeDiagnostics;
        this.tomcatDiagnosticsService = tomcatDiagnosticsService;
        this.driverLoginDiagnosticsService = driverLoginDiagnosticsService;
    }

    public Map<String, Object> snapshotStats() {
        Map<String, Object> stats = new HashMap<>(vehicleWebSocketHandler.snapshotStats());
        stats.putAll(webSocketHandshakeDiagnostics.snapshotStats());
        stats.put("tomcat", tomcatDiagnosticsService.snapshotStats());
        stats.put("driverLogin", driverLoginDiagnosticsService.snapshotStats());
        return stats;
    }
}
