package com.example.shuttle.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DriverLoginDiagnosticsServiceTest {
    @Test
    void snapshotContainsOnlyAggregateCounters() {
        DriverLoginDiagnosticsService service = new DriverLoginDiagnosticsService();
        service.recordPhoneLoginAttempt();
        service.recordPhoneLoginSuccess();
        service.recordWechatPhoneApiAttempt();
        service.recordWechatPhoneApiFailure();
        service.recordAccessTokenRefreshAttempt();
        service.recordAccessTokenRefreshSuccess();

        Map<String, Long> stats = service.snapshotStats();

        assertEquals(1L, stats.get("phoneLoginAttempts"));
        assertEquals(1L, stats.get("phoneLoginSuccesses"));
        assertEquals(0L, stats.get("phoneLoginFailures"));
        assertEquals(1L, stats.get("wechatPhoneApiAttempts"));
        assertEquals(1L, stats.get("wechatPhoneApiFailures"));
        assertEquals(1L, stats.get("accessTokenRefreshSuccesses"));
    }
}
