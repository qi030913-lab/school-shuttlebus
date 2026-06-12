package com.example.shuttle.service;

import com.example.shuttle.ws.VehicleWebSocketHandler;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class WebSocketDiagnosticsService {
    private final VehicleWebSocketHandler vehicleWebSocketHandler;

    public WebSocketDiagnosticsService(VehicleWebSocketHandler vehicleWebSocketHandler) {
        this.vehicleWebSocketHandler = vehicleWebSocketHandler;
    }

    public Map<String, Object> snapshotStats() {
        return vehicleWebSocketHandler.snapshotStats();
    }
}
