package com.example.shuttle.ws;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpAsyncRequestControl;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.Principal;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebSocketHandshakeDiagnosticsTest {

    @Test
    void snapshotReflectsAcceptedHandshake() throws Exception {
        WebSocketHandshakeDiagnostics diagnostics = new WebSocketHandshakeDiagnostics();
        StubServerHttpRequest request = new StubServerHttpRequest();
        StubServerHttpResponse response = new StubServerHttpResponse(HttpStatus.SWITCHING_PROTOCOLS);

        assertTrue(diagnostics.beforeHandshake(request, response, null, Collections.emptyMap()));
        diagnostics.afterHandshake(request, response, null, null);
        diagnostics.recordConnectionAccepted();

        Map<String, Object> stats = diagnostics.snapshotStats();
        assertEquals(1L, stats.get("handshakeBeforeCount"));
        assertEquals(1L, stats.get("handshakeAfterCount"));
        assertEquals(1L, stats.get("handshakeAcceptedCount"));
        assertEquals(0L, stats.get("handshakeRejectedCount"));
        assertEquals(0L, stats.get("handshakeFailureCount"));
        assertEquals(0L, stats.get("handshakeExceptionCount"));
        assertEquals(0L, stats.get("handshakeInFlight"));
    }

    @Test
    void snapshotReflectsRejectedHandshake() throws Exception {
        WebSocketHandshakeDiagnostics diagnostics = new WebSocketHandshakeDiagnostics();
        StubServerHttpRequest request = new StubServerHttpRequest();
        StubServerHttpResponse response = new StubServerHttpResponse(HttpStatus.BAD_REQUEST);

        diagnostics.beforeHandshake(request, response, null, Collections.emptyMap());
        diagnostics.afterHandshake(request, response, null, null);

        Map<String, Object> stats = diagnostics.snapshotStats();
        assertEquals(1L, stats.get("handshakeRejectedCount"));
        assertEquals(1L, stats.get("handshakeFailureCount"));
        assertEquals(0L, stats.get("handshakeExceptionCount"));
    }

    @Test
    void snapshotReflectsRejectedHandshakeWithException() throws Exception {
        WebSocketHandshakeDiagnostics diagnostics = new WebSocketHandshakeDiagnostics();
        StubServerHttpRequest request = new StubServerHttpRequest();
        StubServerHttpResponse response = new StubServerHttpResponse(HttpStatus.BAD_REQUEST);

        diagnostics.beforeHandshake(request, response, null, Collections.emptyMap());
        diagnostics.afterHandshake(request, response, null, new IllegalStateException("reject"));

        Map<String, Object> stats = diagnostics.snapshotStats();
        assertEquals(0L, stats.get("handshakeRejectedCount"));
        assertEquals(1L, stats.get("handshakeFailureCount"));
        assertEquals(1L, stats.get("handshakeExceptionCount"));
    }

    private static final class StubServerHttpRequest implements ServerHttpRequest {
        @Override
        public HttpMethod getMethod() {
            return HttpMethod.GET;
        }

        @Override
        public URI getURI() {
            return URI.create("http://127.0.0.1:8080/ws/vehicles");
        }

        @Override
        public HttpHeaders getHeaders() {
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
        public ServerHttpAsyncRequestControl getAsyncRequestControl(ServerHttpResponse response) {
            return null;
        }

        @Override
        public java.io.InputStream getBody() {
            return java.io.InputStream.nullInputStream();
        }
    }

    private static final class StubServerHttpResponse implements ServerHttpResponse {
        private HttpStatus statusCode;

        private StubServerHttpResponse(HttpStatus statusCode) {
            this.statusCode = statusCode;
        }

        @Override
        public void setStatusCode(org.springframework.http.HttpStatusCode status) {
            this.statusCode = HttpStatus.valueOf(status.value());
        }

        @Override
        public HttpHeaders getHeaders() {
            return new HttpHeaders();
        }

        @Override
        public OutputStream getBody() {
            return new ByteArrayOutputStream();
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }
}
