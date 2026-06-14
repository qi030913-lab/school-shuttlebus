package com.example.shuttle.ws;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class WebSocketHandshakeDiagnostics implements HandshakeInterceptor {
    private final AtomicLong handshakeBeforeCount = new AtomicLong();
    private final AtomicLong handshakeAfterCount = new AtomicLong();
    private final AtomicLong handshakeAcceptedCount = new AtomicLong();
    private final AtomicLong handshakeFailureCount = new AtomicLong();
    private final AtomicLong handshakeExceptionCount = new AtomicLong();

    @Override
    public boolean beforeHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        handshakeBeforeCount.incrementAndGet();
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request,
                               ServerHttpResponse response,
                               WebSocketHandler wsHandler,
                               Exception exception) {
        handshakeAfterCount.incrementAndGet();
        if (exception != null) {
            handshakeExceptionCount.incrementAndGet();
            handshakeFailureCount.incrementAndGet();
        }
    }

    public void recordConnectionAccepted() {
        handshakeAcceptedCount.incrementAndGet();
    }

    public Map<String, Object> snapshotStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("handshakeBeforeCount", handshakeBeforeCount.get());
        stats.put("handshakeAfterCount", handshakeAfterCount.get());
        stats.put("handshakeAcceptedCount", handshakeAcceptedCount.get());
        long rejectedCount = Math.max(0L, handshakeAfterCount.get() - handshakeAcceptedCount.get() - handshakeExceptionCount.get());
        stats.put("handshakeRejectedCount", rejectedCount);
        stats.put("handshakeFailureCount", rejectedCount + handshakeExceptionCount.get());
        stats.put("handshakeExceptionCount", handshakeExceptionCount.get());
        stats.put("handshakeInFlight", handshakeBeforeCount.get() - handshakeAfterCount.get());
        return stats;
    }
}
