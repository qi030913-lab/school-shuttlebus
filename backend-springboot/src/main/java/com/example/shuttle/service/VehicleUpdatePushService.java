package com.example.shuttle.service;

import com.example.shuttle.controller.JsonUtils;
import com.example.shuttle.model.ApiResponse;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.ws.VehicleWebSocketHandler;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class VehicleUpdatePushService {
    private final VehicleWebSocketHandler vehicleWebSocketHandler;

    public VehicleUpdatePushService(VehicleWebSocketHandler vehicleWebSocketHandler) {
        this.vehicleWebSocketHandler = vehicleWebSocketHandler;
    }

    public void pushVehicleUpdate(VehicleLocation location) {
        if (location == null) {
            return;
        }

        String json = JsonUtils.toJson(ApiResponse.ok(Map.of(
                "type", "vehicle_update",
                "vehicle", location
        )));
        vehicleWebSocketHandler.broadcast(json);
    }
}
