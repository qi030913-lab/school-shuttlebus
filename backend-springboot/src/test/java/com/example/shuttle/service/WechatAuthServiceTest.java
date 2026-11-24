package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.model.WxCode2SessionResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WechatAuthServiceTest {

    private WechatMiniAppProperties properties;

    @Mock
    private WechatCode2SessionClient wechatCode2SessionClient;

    @Mock
    private WechatCode2SessionResponseParser responseParser;

    private WechatMockIdentityFactory wechatMockIdentityFactory;
    private WechatAuthService service;

    @BeforeEach
    void setUp() {
        properties = new WechatMiniAppProperties();
        wechatMockIdentityFactory = new WechatMockIdentityFactory();
        service = new WechatAuthService(
                properties,
                wechatCode2SessionClient,
                responseParser,
                wechatMockIdentityFactory
        );
    }

    @Test
    void codeToSessionThrowsWhenCodeIsBlank() {
        assertThrows(IllegalArgumentException.class, () -> service.codeToSession(" ", "BUS-01"));
    }

    @Test
    void codeToSessionReturnsStableMockIdentityWhenMockLoginEnabled() {
        properties.setMockLoginEnabled(true);

        WxCode2SessionResult first = service.codeToSession("code-1", "BUS-01");
        WxCode2SessionResult second = service.codeToSession("code-2", "BUS-01");
        WxCode2SessionResult third = service.codeToSession("code-3", "BUS-02");

        assertTrue(first.isMockMode());
        assertTrue(first.getOpenId().startsWith("mock_"));
        assertTrue(first.getSessionKey().startsWith("mock_session_"));
        assertEquals(first.getOpenId(), second.getOpenId());
        assertEquals(first.getSessionKey(), second.getSessionKey());
        assertNotEquals(first.getOpenId(), third.getOpenId());
        verifyNoInteractions(wechatCode2SessionClient, responseParser);
    }

    @Test
    void codeToSessionThrowsWhenMockDisabledAndWechatConfigMissing() {
        properties.setMockLoginEnabled(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.codeToSession("code-1", "BUS-01"));

        assertFalse(ex.getMessage().isBlank());
    }

    @Test
    void codeToSessionDelegatesToClientAndParserWhenMockDisabled() throws Exception {
        properties.setMockLoginEnabled(false);
        properties.setAppId("app-id");
        properties.setSecret("secret");
        WxCode2SessionResult parsed = new WxCode2SessionResult();
        parsed.setOpenId("openid-real");
        parsed.setSessionKey("session-key");

        when(wechatCode2SessionClient.requestSessionPayload(properties, "code-1"))
                .thenReturn("{\"openid\":\"openid-real\",\"session_key\":\"session-key\"}");
        when(responseParser.parse("{\"openid\":\"openid-real\",\"session_key\":\"session-key\"}"))
                .thenReturn(parsed);

        WxCode2SessionResult result = service.codeToSession("code-1", "BUS-01");

        assertEquals("openid-real", result.getOpenId());
        assertEquals("session-key", result.getSessionKey());
        assertFalse(result.isMockMode());
    }

    @Test
    void codeToSessionWrapsIoExceptionFromClient() throws Exception {
        properties.setMockLoginEnabled(false);
        properties.setAppId("app-id");
        properties.setSecret("secret");
        when(wechatCode2SessionClient.requestSessionPayload(properties, "code-2"))
                .thenThrow(new IOException("network down"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.codeToSession("code-2", "BUS-01"));

        assertTrue(ex.getMessage().contains("调用微信登录接口失败"));
    }
}
