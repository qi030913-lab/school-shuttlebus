package com.example.shuttle.ws;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketExtension;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.Principal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class VehicleWebSocketHandlerTest {

    @Test
    void afterConnectionClosedRemovesDecoratedSessionBySessionId() throws Exception {
        VehicleWebSocketHandler handler = new VehicleWebSocketHandler(new WebSocketHandshakeDiagnostics());
        StubWebSocketSession rawSession = new StubWebSocketSession("session-1");

        handler.afterConnectionEstablished(rawSession);
        assertEquals(1, handler.snapshotStats().get("activeSessions"));

        handler.afterConnectionClosed(rawSession, CloseStatus.NORMAL);

        assertEquals(0, handler.snapshotStats().get("activeSessions"));
        assertEquals(1L, handler.snapshotStats().get("totalClosed"));
        assertEquals(1L, handler.snapshotStats().get("closedNormal"));
    }

    @Test
    void broadcastRemovesClosedSessionAndSkipsDelivery() throws Exception {
        VehicleWebSocketHandler handler = new VehicleWebSocketHandler(new WebSocketHandshakeDiagnostics());
        StubWebSocketSession rawSession = new StubWebSocketSession("session-2");

        handler.afterConnectionEstablished(rawSession);
        rawSession.setOpen(false);

        handler.broadcast("{\"type\":\"vehicle_update\"}");

        assertEquals(0, handler.snapshotStats().get("activeSessions"));
        assertEquals(1L, handler.snapshotStats().get("broadcastAttempts"));
        assertEquals(0L, handler.snapshotStats().get("broadcastDelivered"));
        assertEquals(1L, handler.snapshotStats().get("skippedClosedSessions"));
    }

    @Test
    void transportErrorClosesTrackedDecoratedSession() throws Exception {
        VehicleWebSocketHandler handler = new VehicleWebSocketHandler(new WebSocketHandshakeDiagnostics());
        StubWebSocketSession rawSession = new StubWebSocketSession("session-3");

        handler.afterConnectionEstablished(rawSession);
        handler.handleTransportError(rawSession, new IOException("boom"));

        assertFalse(rawSession.isOpen());
        assertEquals(0, handler.snapshotStats().get("activeSessions"));
        assertEquals(1L, handler.snapshotStats().get("transportErrors"));
    }

    private static final class StubWebSocketSession implements WebSocketSession {
        private final String id;
        private boolean open = true;

        private StubWebSocketSession(String id) {
            this.id = id;
        }

        void setOpen(boolean open) {
            this.open = open;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public URI getUri() {
            return URI.create("ws://127.0.0.1/ws/vehicles");
        }

        @Override
        public Map<String, Object> getAttributes() {
            return Collections.emptyMap();
        }

        @Override
        public HttpHeaders getHandshakeHeaders() {
            return HttpHeaders.EMPTY;
        }

        @Override
        public Principal getPrincipal() {
            return null;
        }

        @Override
        public InetSocketAddress getLocalAddress() {
            return null;
        }

        @Override
        public InetSocketAddress getRemoteAddress() {
            return null;
        }

        @Override
        public String getAcceptedProtocol() {
            return null;
        }

        @Override
        public void setTextMessageSizeLimit(int messageSizeLimit) {
        }

        @Override
        public int getTextMessageSizeLimit() {
            return 0;
        }

        @Override
        public void setBinaryMessageSizeLimit(int messageSizeLimit) {
        }

        @Override
        public int getBinaryMessageSizeLimit() {
            return 0;
        }

        @Override
        public List<WebSocketExtension> getExtensions() {
            return Collections.emptyList();
        }

        @Override
        public void sendMessage(org.springframework.web.socket.WebSocketMessage<?> message) {
        }

        @Override
        public boolean isOpen() {
            return open;
        }

        @Override
        public void close() {
            open = false;
        }

        @Override
        public void close(CloseStatus status) {
            open = false;
        }
    }
}
