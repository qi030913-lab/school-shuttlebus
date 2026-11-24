package com.example.shuttle.config;

import com.example.shuttle.ws.VehicleWebSocketHandler;
import com.example.shuttle.ws.WebSocketHandshakeDiagnostics;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.List;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private static final List<String> DEFAULT_ALLOWED_ORIGIN_PATTERNS = List.of("https://servicewechat.com");

    private final VehicleWebSocketHandler vehicleWebSocketHandler;
    private final WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics;
    private final ShuttleSecurityProperties shuttleSecurityProperties;

    public WebSocketConfig(VehicleWebSocketHandler vehicleWebSocketHandler,
                           WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics,
                           ShuttleSecurityProperties shuttleSecurityProperties) {
        this.vehicleWebSocketHandler = vehicleWebSocketHandler;
        this.webSocketHandshakeDiagnostics = webSocketHandshakeDiagnostics;
        this.shuttleSecurityProperties = shuttleSecurityProperties;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        List<String> allowedOriginPatterns = shuttleSecurityProperties.getWebsocketAllowedOriginPatterns().isEmpty()
                ? DEFAULT_ALLOWED_ORIGIN_PATTERNS
                : shuttleSecurityProperties.getWebsocketAllowedOriginPatterns();
        registry.addHandler(vehicleWebSocketHandler, "/ws/vehicles")
                .addInterceptors(webSocketHandshakeDiagnostics)
                .setAllowedOriginPatterns(allowedOriginPatterns.toArray(String[]::new));
    }
}
