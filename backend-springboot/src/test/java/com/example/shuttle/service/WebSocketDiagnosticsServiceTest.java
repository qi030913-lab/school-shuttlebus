package com.example.shuttle.service;

import com.example.shuttle.ws.VehicleWebSocketHandler;
import com.example.shuttle.ws.WebSocketHandshakeDiagnostics;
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
    @Mock
    private WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics;
    @Mock
    private TomcatDiagnosticsService tomcatDiagnosticsService;
    @Mock
    private DriverLoginDiagnosticsService driverLoginDiagnosticsService;

    private WebSocketDiagnosticsService webSocketDiagnosticsService;

    @BeforeEach
    void setUp() {
        webSocketDiagnosticsService = new WebSocketDiagnosticsService(
                vehicleWebSocketHandler,
                webSocketHandshakeDiagnostics,
                tomcatDiagnosticsService,
                driverLoginDiagnosticsService
        );
    }

    @Test
    void snapshotStatsDelegatesToHandler() {
        when(vehicleWebSocketHandler.snapshotStats()).thenReturn(Map.of("activeSessions", 3L));
        when(webSocketHandshakeDiagnostics.snapshotStats()).thenReturn(Map.of("handshakeAcceptedCount", 2L));
        when(tomcatDiagnosticsService.snapshotStats()).thenReturn(Map.of("connectorCount", 1));
        when(driverLoginDiagnosticsService.snapshotStats()).thenReturn(Map.of("phoneLoginAttempts", 4L));

        Map<String, Object> stats = webSocketDiagnosticsService.snapshotStats();

        assertEquals(3L, stats.get("activeSessions"));
        assertEquals(2L, stats.get("handshakeAcceptedCount"));
        assertEquals(Map.of("connectorCount", 1), stats.get("tomcat"));
        assertEquals(Map.of("phoneLoginAttempts", 4L), stats.get("driverLogin"));
    }
}
