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

    public WebSocketDiagnosticsService(VehicleWebSocketHandler vehicleWebSocketHandler,
                                      WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics,
                                      TomcatDiagnosticsService tomcatDiagnosticsService) {
        this.vehicleWebSocketHandler = vehicleWebSocketHandler;
        this.webSocketHandshakeDiagnostics = webSocketHandshakeDiagnostics;
        this.tomcatDiagnosticsService = tomcatDiagnosticsService;
    }

    public Map<String, Object> snapshotStats() {
        Map<String, Object> stats = new HashMap<>(vehicleWebSocketHandler.snapshotStats());
        stats.putAll(webSocketHandshakeDiagnostics.snapshotStats());
        stats.put("tomcat", tomcatDiagnosticsService.snapshotStats());
        return stats;
    }
}
