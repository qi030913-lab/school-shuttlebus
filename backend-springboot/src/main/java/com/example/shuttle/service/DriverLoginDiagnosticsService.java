package com.example.shuttle.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class DriverLoginDiagnosticsService {
    private final AtomicLong phoneLoginAttempts = new AtomicLong();
    private final AtomicLong phoneLoginSuccesses = new AtomicLong();
    private final AtomicLong phoneLoginFailures = new AtomicLong();
    private final AtomicLong wechatPhoneApiAttempts = new AtomicLong();
    private final AtomicLong wechatPhoneApiSuccesses = new AtomicLong();
    private final AtomicLong wechatPhoneApiFailures = new AtomicLong();
    private final AtomicLong accessTokenRefreshAttempts = new AtomicLong();
    private final AtomicLong accessTokenRefreshSuccesses = new AtomicLong();
    private final AtomicLong accessTokenRefreshFailures = new AtomicLong();

    public void recordPhoneLoginAttempt() {
        phoneLoginAttempts.incrementAndGet();
    }

    public void recordPhoneLoginSuccess() {
        phoneLoginSuccesses.incrementAndGet();
    }

    public void recordPhoneLoginFailure() {
        phoneLoginFailures.incrementAndGet();
    }

    public void recordWechatPhoneApiAttempt() {
        wechatPhoneApiAttempts.incrementAndGet();
    }

    public void recordWechatPhoneApiSuccess() {
        wechatPhoneApiSuccesses.incrementAndGet();
    }

    public void recordWechatPhoneApiFailure() {
        wechatPhoneApiFailures.incrementAndGet();
    }

    public void recordAccessTokenRefreshAttempt() {
        accessTokenRefreshAttempts.incrementAndGet();
    }

    public void recordAccessTokenRefreshSuccess() {
        accessTokenRefreshSuccesses.incrementAndGet();
    }

    public void recordAccessTokenRefreshFailure() {
        accessTokenRefreshFailures.incrementAndGet();
    }

    public Map<String, Long> snapshotStats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("phoneLoginAttempts", phoneLoginAttempts.get());
        stats.put("phoneLoginSuccesses", phoneLoginSuccesses.get());
        stats.put("phoneLoginFailures", phoneLoginFailures.get());
        stats.put("wechatPhoneApiAttempts", wechatPhoneApiAttempts.get());
        stats.put("wechatPhoneApiSuccesses", wechatPhoneApiSuccesses.get());
        stats.put("wechatPhoneApiFailures", wechatPhoneApiFailures.get());
        stats.put("accessTokenRefreshAttempts", accessTokenRefreshAttempts.get());
        stats.put("accessTokenRefreshSuccesses", accessTokenRefreshSuccesses.get());
        stats.put("accessTokenRefreshFailures", accessTokenRefreshFailures.get());
        return stats;
    }
}
