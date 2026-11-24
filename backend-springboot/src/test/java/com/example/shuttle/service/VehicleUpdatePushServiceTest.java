package com.example.shuttle.service;

import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.ws.VehicleWebSocketHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class VehicleUpdatePushServiceTest {
    @Mock
    private VehicleWebSocketHandler vehicleWebSocketHandler;

    private VehicleUpdatePushService vehicleUpdatePushService;

    @BeforeEach
    void setUp() {
        vehicleUpdatePushService = new VehicleUpdatePushService(vehicleWebSocketHandler);
    }

    @Test
    void pushVehicleUpdateSkipsBroadcastWhenLocationIsNull() {
        vehicleUpdatePushService.pushVehicleUpdate(null);

        verify(vehicleWebSocketHandler, never()).broadcast(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void pushVehicleUpdateBroadcastsVehicleSnapshotPayload() {
        VehicleLocation location = new VehicleLocation();
        location.setVehicleId("BUS-01");
        location.setRouteId("R1");
        location.setStatus("RUNNING");

        vehicleUpdatePushService.pushVehicleUpdate(location);

        verify(vehicleWebSocketHandler).broadcast(contains("vehicle_update"));
        verify(vehicleWebSocketHandler).broadcast(contains("BUS-01"));
        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(vehicleWebSocketHandler).broadcast(payloadCaptor.capture());
        assertFalse(payloadCaptor.getValue().contains("\"success\""));
        assertFalse(payloadCaptor.getValue().contains("\"data\""));
    }
}
