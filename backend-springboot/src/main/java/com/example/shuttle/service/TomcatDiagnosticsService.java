package com.example.shuttle.service;

import org.apache.catalina.connector.Connector;
import org.apache.catalina.core.StandardService;
import org.apache.coyote.AbstractProtocol;
import org.apache.coyote.ProtocolHandler;
import org.springframework.boot.web.embedded.tomcat.TomcatWebServer;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Service
public class TomcatDiagnosticsService {
    private final ServletWebServerApplicationContext applicationContext;

    public TomcatDiagnosticsService(ServletWebServerApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    public Map<String, Object> snapshotStats() {
        Map<String, Object> stats = new HashMap<>();
        if (!(applicationContext.getWebServer() instanceof TomcatWebServer tomcatWebServer)) {
            stats.put("webServerType", applicationContext.getWebServer().getClass().getName());
            return stats;
        }

        org.apache.catalina.Service service = tomcatWebServer.getTomcat().getService();
        if (!(service instanceof StandardService standardService)) {
            stats.put("serviceType", service.getClass().getName());
            return stats;
        }

        Connector[] connectors = standardService.findConnectors();
        stats.put("connectorCount", connectors.length);

        Map<String, Object> connectorStats = new LinkedHashMap<>();
        for (Connector connector : connectors) {
            connectorStats.put(String.valueOf(connector.getPort()), snapshotConnector(connector));
        }
        stats.put("connectors", connectorStats);
        return stats;
    }

    private Map<String, Object> snapshotConnector(Connector connector) {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("port", connector.getPort());
        stats.put("localPort", connector.getLocalPort());
        stats.put("protocol", connector.getProtocol());
        stats.put("protocolHandlerClassName", connector.getProtocolHandlerClassName());

        ProtocolHandler protocolHandler = connector.getProtocolHandler();
        if (protocolHandler instanceof AbstractProtocol<?> protocol) {
            stats.put("acceptCount", protocol.getAcceptCount());
            stats.put("maxConnections", protocol.getMaxConnections());
            stats.put("currentConnectionCount", protocol.getConnectionCount());
            stats.put("maxThreads", protocol.getMaxThreads());
            stats.put("minSpareThreads", protocol.getMinSpareThreads());
            stats.put("waitingProcessorCount", protocol.getWaitingProcessorCount());
            stats.put("keepAliveTimeout", protocol.getKeepAliveTimeout());
            stats.put("connectionTimeout", protocol.getConnectionTimeout());
        }

        Executor executor = protocolHandler.getExecutor();
        if (executor instanceof ThreadPoolExecutor threadPoolExecutor) {
            stats.put("executorType", threadPoolExecutor.getClass().getName());
            stats.put("executorPoolSize", threadPoolExecutor.getPoolSize());
            stats.put("executorCorePoolSize", threadPoolExecutor.getCorePoolSize());
            stats.put("executorMaximumPoolSize", threadPoolExecutor.getMaximumPoolSize());
            stats.put("executorActiveCount", threadPoolExecutor.getActiveCount());
            stats.put("executorQueueSize", threadPoolExecutor.getQueue().size());
            stats.put("executorCompletedTaskCount", threadPoolExecutor.getCompletedTaskCount());
            stats.put("executorTaskCount", threadPoolExecutor.getTaskCount());
            return stats;
        }

        if (executor != null) {
            stats.put("executorType", executor.getClass().getName());
        }
        return stats;
    }
}
