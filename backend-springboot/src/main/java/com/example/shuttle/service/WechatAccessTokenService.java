package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.exception.WechatServiceException;
import com.example.shuttle.model.WechatAccessTokenResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;

@Service
public class WechatAccessTokenService {
    private static final long REFRESH_EARLY_SECONDS = 120;

    private final WechatMiniAppProperties properties;
    private final WechatAccessTokenClient client;
    private final WechatAccessTokenResponseParser responseParser;
    private final Clock clock;
    private final DriverLoginDiagnosticsService diagnosticsService;
    private final Object refreshLock = new Object();
    private volatile CachedToken cachedToken;
    private boolean forceRefreshNext;

    @Autowired
    public WechatAccessTokenService(WechatMiniAppProperties properties,
                                    WechatAccessTokenClient client,
                                    WechatAccessTokenResponseParser responseParser,
                                    DriverLoginDiagnosticsService diagnosticsService) {
        this(properties, client, responseParser, diagnosticsService, Clock.systemUTC());
    }

    WechatAccessTokenService(WechatMiniAppProperties properties,
                             WechatAccessTokenClient client,
                             WechatAccessTokenResponseParser responseParser,
                             DriverLoginDiagnosticsService diagnosticsService,
                             Clock clock) {
        this.properties = properties;
        this.client = client;
        this.responseParser = responseParser;
        this.diagnosticsService = diagnosticsService;
        this.clock = clock;
    }

    public String getAccessToken() {
        ensureWechatConfigPresent();
        Instant now = clock.instant();
        CachedToken current = cachedToken;
        if (current != null && now.isBefore(current.refreshAt())) {
            return current.value();
        }
        synchronized (refreshLock) {
            now = clock.instant();
            current = cachedToken;
            if (current != null && now.isBefore(current.refreshAt())) {
                return current.value();
            }
            cachedToken = requestFreshToken(now);
            return cachedToken.value();
        }
    }

    public void invalidate(String token) {
        synchronized (refreshLock) {
            if (cachedToken != null && cachedToken.value().equals(token)) {
                cachedToken = null;
                forceRefreshNext = true;
            }
        }
    }

    private CachedToken requestFreshToken(Instant now) {
        diagnosticsService.recordAccessTokenRefreshAttempt();
        try {
            boolean forceRefresh = forceRefreshNext;
            WechatAccessTokenResult result = responseParser.parse(
                    client.requestAccessTokenPayload(properties, forceRefresh)
            );
            forceRefreshNext = false;
            long cacheSeconds = Math.max(1, result.expiresInSeconds() - REFRESH_EARLY_SECONDS);
            diagnosticsService.recordAccessTokenRefreshSuccess();
            return new CachedToken(result.accessToken(), now.plusSeconds(cacheSeconds));
        } catch (InterruptedException ex) {
            diagnosticsService.recordAccessTokenRefreshFailure();
            Thread.currentThread().interrupt();
            throw new WechatServiceException("获取微信接口调用凭据被中断", ex);
        } catch (IOException ex) {
            diagnosticsService.recordAccessTokenRefreshFailure();
            throw new WechatServiceException("获取微信接口调用凭据失败", ex);
        } catch (RuntimeException ex) {
            diagnosticsService.recordAccessTokenRefreshFailure();
            throw ex;
        }
    }

    private void ensureWechatConfigPresent() {
        if (properties.getAppId() == null || properties.getAppId().isBlank()
                || properties.getSecret() == null || properties.getSecret().isBlank()) {
            throw new WechatServiceException("微信小程序 AppID 或密钥未配置");
        }
    }

    private record CachedToken(String value, Instant refreshAt) {
    }
}
