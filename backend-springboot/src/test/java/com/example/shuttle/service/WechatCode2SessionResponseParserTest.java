package com.example.shuttle.service;

import com.example.shuttle.model.WxCode2SessionResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WechatCode2SessionResponseParserTest {
    private WechatCode2SessionResponseParser responseParser;

    @BeforeEach
    void setUp() {
        responseParser = new WechatCode2SessionResponseParser();
    }

    @Test
    void parseReturnsSessionResultWhenPayloadIsValid() throws IOException {
        WxCode2SessionResult result = responseParser.parse("""
                {"openid":"openid-1","session_key":"session-1"}
                """);

        assertEquals("openid-1", result.getOpenId());
        assertEquals("session-1", result.getSessionKey());
        assertFalse(result.isMockMode());
    }

    @Test
    void parseThrowsWhenWechatReturnsErrorCode() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> responseParser.parse("""
                        {"errcode":40029,"errmsg":"invalid code"}
                        """));

        assertEquals("微信登录失败: invalid code", ex.getMessage());
    }

    @Test
    void parseThrowsWhenOpenIdMissing() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> responseParser.parse("""
                        {"session_key":"session-only"}
                        """));

        assertEquals("微信登录失败: 未返回 openid", ex.getMessage());
    }
}
