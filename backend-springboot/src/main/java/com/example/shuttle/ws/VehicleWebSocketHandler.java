package com.example.shuttle.ws;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.SessionLimitExceededException;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.RejectedExecutionException;

@Component
public class VehicleWebSocketHandler extends TextWebSocketHandler {
    private static final int SEND_TIME_LIMIT_MS = 5000;
    private static final int SEND_BUFFER_SIZE_BYTES = 512 * 1024;
    private static final int BROADCAST_THREAD_COUNT = Math.max(4, Math.min(16, Runtime.getRuntime().availableProcessors() * 2));
    private static final int BROADCAST_QUEUE_CAPACITY = 20_000;

    private final WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics;
    private final Executor broadcastExecutor;
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final AtomicLong totalConnections = new AtomicLong();
    private final AtomicLong totalClosed = new AtomicLong();
    private final AtomicLong transportErrors = new AtomicLong();
    private final AtomicLong broadcastAttempts = new AtomicLong();
    private final AtomicLong broadcastFanOutSubmitted = new AtomicLong();
    private final AtomicLong broadcastFanOutCompleted = new AtomicLong();
    private final AtomicLong broadcastFanOutRejected = new AtomicLong();
    private final AtomicLong broadcastDelivered = new AtomicLong();
    private final AtomicLong broadcastRejected = new AtomicLong();
    private final AtomicLong skippedClosedSessions = new AtomicLong();
    private final AtomicLong ioErrors = new AtomicLong();
    private final AtomicLong illegalStateErrors = new AtomicLong();
    private final AtomicLong sessionLimitExceeded = new AtomicLong();
    private final AtomicLong sessionLimitExceededSendTime = new AtomicLong();
    private final AtomicLong sessionLimitExceededBufferSize = new AtomicLong();
    private final AtomicLong sessionLimitExceededOther = new AtomicLong();
    private final AtomicLong closedSessionNotReliable = new AtomicLong();
    private final AtomicLong closedServerError = new AtomicLong();
    private final AtomicLong closedNormal = new AtomicLong();
    private final AtomicLong closedOther = new AtomicLong();

    @Autowired
    public VehicleWebSocketHandler(WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics) {
        this(webSocketHandshakeDiagnostics, createBroadcastExecutor());
    }

    VehicleWebSocketHandler(WebSocketHandshakeDiagnostics webSocketHandshakeDiagnostics, Executor broadcastExecutor) {
        this.webSocketHandshakeDiagnostics = webSocketHandshakeDiagnostics;
        this.broadcastExecutor = broadcastExecutor;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        totalConnections.incrementAndGet();
        webSocketHandshakeDiagnostics.recordConnectionAccepted();
        sessions.put(session.getId(), decorateSession(session));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        unregisterSession(session);
        totalClosed.incrementAndGet();
        incrementClosedStatus(status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        transportErrors.incrementAndGet();
        if (exception instanceof SessionLimitExceededException) {
            recordSessionLimitExceeded((SessionLimitExceededException) exception);
            removeSession(session, ((SessionLimitExceededException) exception).getStatus());
            return;
        }
        removeSession(session, CloseStatus.SERVER_ERROR);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        session.sendMessage(new TextMessage("connected"));
    }

    public void broadcast(String json) {
        broadcastAttempts.incrementAndGet();
        WebSocketMessage<String> message = new TextMessage(json);

        broadcastFanOutSubmitted.incrementAndGet();
        try {
            broadcastExecutor.execute(() -> fanOutBroadcast(message));
        } catch (RejectedExecutionException ex) {
            broadcastFanOutRejected.incrementAndGet();
            broadcastRejected.incrementAndGet();
        }
    }

    private void fanOutBroadcast(WebSocketMessage<String> message) {
        for (WebSocketSession session : sessions.values()) {
            if (!session.isOpen()) {
                skippedClosedSessions.incrementAndGet();
                unregisterSession(session);
                continue;
            }

            try {
                broadcastExecutor.execute(() -> sendBroadcastMessage(session, message));
            } catch (RejectedExecutionException ex) {
                broadcastRejected.incrementAndGet();
            }
        }
        broadcastFanOutCompleted.incrementAndGet();
    }

    public Map<String, Object> snapshotStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("broadcastThreadCount", BROADCAST_THREAD_COUNT);
        stats.put("broadcastQueueCapacity", BROADCAST_QUEUE_CAPACITY);
        stats.put(\u0022sendTimeLimitMs\u0022, SEND_TIME_LIMIT_MS);
        stats.put(\u0022sendBufferSizeBytes\u0022, SEND_BUFFER_SIZE_BYTES);
        stats.put(\u0022activeSessions\u0022, sessions.size());
        stats.put(\u0022totalConnections\u0022, totalConnections.get());
        stats.put(\u0022totalClosed\u0022, totalClosed.get());
        stats.put(\u0022transportErrors\u0022, transportErrors.get());
        stats.put(\u0022broadcastAttempts\u0022, broadcastAttempts.get());
        stats.put("broadcastFanOutSubmitted", broadcastFanOutSubmitted.get());
        stats.put("broadcastFanOutCompleted", broadcastFanOutCompleted.get());
        stats.put("broadcastFanOutRejected", broadcastFanOutRejected.get());
        stats.put(\u0022broadcastDelivered\u0022, broadcastDelivered.get());
        stats.put("broadcastRejected", broadcastRejected.get());
        stats.put(\u0022skippedClosedSessions\u0022, skippedClosedSessions.get());
        stats.put(\u0022ioErrors\u0022, ioErrors.get());
        stats.put(\u0022illegalStateErrors\u0022, illegalStateErrors.get());
        stats.put(\u0022sessionLimitExceeded\u0022, sessionLimitExceeded.get());
        stats.put(\u0022sessionLimitExceededSendTime\u0022, sessionLimitExceededSendTime.get());
        stats.put(\u0022sessionLimitExceededBufferSize\u0022, sessionLimitExceededBufferSize.get());
        stats.put(\u0022sessionLimitExceededOther\u0022, sessionLimitExceededOther.get());
        stats.put(\u0022closedSessionNotReliable\u0022, closedSessionNotReliable.get());
        stats.put(\u0022closedServerError\u0022, closedServerError.get());
        stats.put(\u0022closedNormal\u0022, closedNormal.get());
        stats.put(\u0022closedOther\u0022, closedOther.get());
        if (broadcastExecutor instanceof ThreadPoolExecutor executor) {
            stats.put("broadcastExecutorPoolSize", executor.getPoolSize());
            stats.put("broadcastExecutorActiveCount", executor.getActiveCount());
            stats.put("broadcastExecutorQueueSize", executor.getQueue().size());
            stats.put("broadcastExecutorCompletedTaskCount", executor.getCompletedTaskCount());
            stats.put("broadcastExecutorTaskCount", executor.getTaskCount());
        }
        return stats;
    }

    @PreDestroy
    public void shutdown() {
        if (broadcastExecutor instanceof ThreadPoolExecutor executor) {
            executor.shutdownNow();
        }
    }

    private void sendBroadcastMessage(WebSocketSession session, WebSocketMessage<String> message) {
        if (!session.isOpen()) {
            skippedClosedSessions.incrementAndGet();
            unregisterSession(session);
            return;
        }

        try {
            session.sendMessage(message);
            broadcastDelivered.incrementAndGet();
        } catch (SessionLimitExceededException ex) {
            recordSessionLimitExceeded(ex);
            removeSession(session, ex.getStatus());
        } catch (IOException ex) {
            ioErrors.incrementAndGet();
            removeSession(session, CloseStatus.SERVER_ERROR);
        } catch (IllegalStateException ex) {
            illegalStateErrors.incrementAndGet();
            removeSession(session, CloseStatus.SERVER_ERROR);
        }
    }

    private static ThreadPoolExecutor createBroadcastExecutor() {
        AtomicInteger threadIndex = new AtomicInteger();
        ThreadFactory threadFactory = (task) -> {
            Thread thread = new Thread(task, "vehicle-ws-broadcast-" + threadIndex.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        return new ThreadPoolExecutor(
                BROADCAST_THREAD_COUNT,
                BROADCAST_THREAD_COUNT,
                30L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(BROADCAST_QUEUE_CAPACITY),
                threadFactory,
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    private WebSocketSession decorateSession(WebSocketSession session) {
        if (session instanceof ConcurrentWebSocketSessionDecorator) {
            return session;
        }
        return new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, SEND_BUFFER_SIZE_BYTES);
    }

    private void removeSession(WebSocketSession session, CloseStatus closeStatus) {
        if (session == null) {
            return;
        }

        WebSocketSession trackedSession = unregisterSession(session);
        WebSocketSession sessionToClose = trackedSession == null ? session : trackedSession;
        if (sessionToClose.isOpen()) {
            try {
                sessionToClose.close(closeStatus);
            } catch (IOException ignored) {
            }
        }
    }

    private WebSocketSession unregisterSession(WebSocketSession session) {
        if (session == null) {
            return null;
        }
        return sessions.remove(session.getId());
    }

    private void incrementClosedStatus(CloseStatus status) {
        if (status == null) {
            closedOther.incrementAndGet();
            return;
        }
        if (CloseStatus.NORMAL.equals(status)) {
            closedNormal.incrementAndGet();
            return;
        }
        if (CloseStatus.SERVER_ERROR.equals(status)) {
            closedServerError.incrementAndGet();
            return;
        }
        if (CloseStatus.SESSION_NOT_RELIABLE.equals(status)) {
            closedSessionNotReliable.incrementAndGet();
            return;
        }
        closedOther.incrementAndGet();
    }

    private void recordSessionLimitExceeded(SessionLimitExceededException ex) {
        sessionLimitExceeded.incrementAndGet();
        String message = ex.getMessage();
        if (message == null) {
            sessionLimitExceededOther.incrementAndGet();
            return;
        }
        if (message.startsWith(\u0022Send time \u0022)) {
            sessionLimitExceededSendTime.incrementAndGet();
            return;
        }
        if (message.startsWith(\u0022Buffer size \u0022)) {
            sessionLimitExceededBufferSize.incrementAndGet();
            return;
        }
        sessionLimitExceededOther.incrementAndGet();
    }
}
