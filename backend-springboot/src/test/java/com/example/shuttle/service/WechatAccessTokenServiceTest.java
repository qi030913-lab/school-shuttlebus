package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.model.WechatAccessTokenResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WechatAccessTokenServiceTest {
    private WechatMiniAppProperties properties;
    @Mock
    private WechatAccessTokenClient client;
    @Mock
    private WechatAccessTokenResponseParser parser;
    private WechatAccessTokenService service;

    @BeforeEach
    void setUp() {
        properties = new WechatMiniAppProperties();
        properties.setAppId("app-id");
        properties.setSecret("secret");
        service = new WechatAccessTokenService(
                properties,
                client,
                parser,
                new DriverLoginDiagnosticsService(),
                Clock.fixed(Instant.parse("2026-07-17T10:00:00Z"), ZoneOffset.UTC)
        );
    }

    @Test
    void getAccessTokenCachesAndInvalidateRefreshesToken() throws Exception {
        when(client.requestAccessTokenPayload(properties, false)).thenReturn("payload-1");
        when(client.requestAccessTokenPayload(properties, true)).thenReturn("payload-2");
        when(parser.parse("payload-1")).thenReturn(new WechatAccessTokenResult("token-1", 7200));
        when(parser.parse("payload-2")).thenReturn(new WechatAccessTokenResult("token-2", 7200));

        assertEquals("token-1", service.getAccessToken());
        assertEquals("token-1", service.getAccessToken());
        service.invalidate("token-1");
        assertEquals("token-2", service.getAccessToken());

        verify(client).requestAccessTokenPayload(properties, false);
        verify(client).requestAccessTokenPayload(properties, true);
    }

    @Test
    void concurrentRequestsShareOneRefresh() throws Exception {
        when(client.requestAccessTokenPayload(properties, false)).thenReturn("payload");
        when(parser.parse("payload")).thenReturn(new WechatAccessTokenResult("shared-token", 7200));
        var executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<String>> tasks = new ArrayList<>();
            for (int index = 0; index < 16; index++) {
                tasks.add(service::getAccessToken);
            }
            List<Future<String>> futures = executor.invokeAll(tasks);
            for (Future<String> future : futures) {
                assertEquals("shared-token", future.get());
            }
        } finally {
            executor.shutdownNow();
        }
        verify(client, times(1)).requestAccessTokenPayload(properties, false);
    }
}
