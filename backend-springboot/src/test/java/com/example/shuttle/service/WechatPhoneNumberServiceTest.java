package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.exception.WechatAccessTokenInvalidException;
import com.example.shuttle.exception.WechatPhoneAuthorizationException;
import com.example.shuttle.model.WechatPhoneNumberResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WechatPhoneNumberServiceTest {
    private static final Instant NOW = Instant.parse("2026-07-17T10:00:00Z");
    private WechatMiniAppProperties properties;
    @Mock
    private WechatAccessTokenService accessTokenService;
    @Mock
    private WechatPhoneNumberClient client;
    @Mock
    private WechatPhoneNumberResponseParser parser;
    private WechatPhoneNumberService service;

    @BeforeEach
    void setUp() {
        properties = new WechatMiniAppProperties();
        properties.setAppId("app-id");
        service = new WechatPhoneNumberService(
                properties,
                accessTokenService,
                client,
                parser,
                new DriverLoginDiagnosticsService(),
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void getPhoneNumberSupportsExplicitDevelopmentMockOnly() {
        properties.setMockLoginEnabled(true);

        WechatPhoneNumberResult result = service.getPhoneNumber("mock-phone:13800000001", "mock-openid");

        assertEquals("13800000001", result.purePhoneNumber());
        assertThrows(WechatPhoneAuthorizationException.class,
                () -> service.getPhoneNumber("13800000001", "mock-openid"));
    }

    @Test
    void getPhoneNumberRefreshesInvalidAccessTokenOnce() throws Exception {
        properties.setMockLoginEnabled(false);
        when(accessTokenService.getAccessToken()).thenReturn("old-token", "new-token");
        when(client.requestPhoneNumberPayload("old-token", "phone-code", "openid"))
                .thenReturn("old-payload");
        when(client.requestPhoneNumberPayload("new-token", "phone-code", "openid"))
                .thenReturn("new-payload");
        when(parser.parse("old-payload")).thenThrow(new WechatAccessTokenInvalidException());
        WechatPhoneNumberResult phone = validPhoneResult(NOW.minusSeconds(30));
        when(parser.parse("new-payload")).thenReturn(phone);

        assertEquals(phone, service.getPhoneNumber("phone-code", "openid"));
        verify(accessTokenService).invalidate("old-token");
    }

    @Test
    void getPhoneNumberRejectsMismatchedAppIdAndExpiredWatermark() throws Exception {
        properties.setMockLoginEnabled(false);
        when(accessTokenService.getAccessToken()).thenReturn("token");
        when(client.requestPhoneNumberPayload("token", "bad-app", "openid")).thenReturn("bad-app-payload");
        when(parser.parse("bad-app-payload")).thenReturn(new WechatPhoneNumberResult(
                "+8613800000001", "13800000001", "86", "another-app", NOW.getEpochSecond()
        ));
        assertThrows(WechatPhoneAuthorizationException.class,
                () -> service.getPhoneNumber("bad-app", "openid"));

        when(client.requestPhoneNumberPayload("token", "expired", "openid")).thenReturn("expired-payload");
        when(parser.parse("expired-payload")).thenReturn(validPhoneResult(NOW.minusSeconds(361)));
        assertThrows(WechatPhoneAuthorizationException.class,
                () -> service.getPhoneNumber("expired", "openid"));
    }

    private WechatPhoneNumberResult validPhoneResult(Instant timestamp) {
        return new WechatPhoneNumberResult(
                "+8613800000001",
                "13800000001",
                "86",
                "app-id",
                timestamp.getEpochSecond()
        );
    }
}
