package com.example.shuttle.config;

import com.example.shuttle.ws.VehicleWebSocketHandler;
import com.example.shuttle.ws.WebSocketHandshakeDiagnostics;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final VehicleWebSocketHandler vehicleWebSocketHandler;
    private final WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics;

    public WebSocketConfig(VehicleWebSocketHandler vehicleWebSocketHandler,
                           WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics) {
        this.vehicleWebSocketHandler = vehicleWebSocketHandler;
        this.webSocketHandshakeDiagnostics = webSocketHandshakeDiagnostics;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(vehicleWebSocketHandler, "/ws/vehicles")
                .addInterceptors(webSocketHandshakeDiagnostics)
                .setAllowedOriginPatterns("*");
    }
}
