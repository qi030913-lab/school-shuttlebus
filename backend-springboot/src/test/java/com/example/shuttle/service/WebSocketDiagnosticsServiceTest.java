package com.example.shuttle.service;

import com.example.shuttle.ws.VehicleWebSocketHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketDiagnosticsServiceTest {
    @Mock
    private VehicleWebSocketHandler vehicleWebSocketHandler;

    private WebSocketDiagnosticsService webSocketDiagnosticsService;

    @BeforeEach
    void setUp() {
        webSocketDiagnosticsService = new WebSocketDiagnosticsService(vehicleWebSocketHandler);
    }

    @Test
    void snapshotStatsDelegatesToHandler() {
        when(vehicleWebSocketHandler.snapshotStats()).thenReturn(Map.of("activeSessions", 3L));

        Map<String, Object> stats = webSocketDiagnosticsService.snapshotStats();

        assertEquals(3L, stats.get("activeSessions"));
    }
}
