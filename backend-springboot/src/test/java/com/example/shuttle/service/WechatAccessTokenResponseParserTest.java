package com.example.shuttle.service;

import com.example.shuttle.exception.WechatServiceException;
import com.example.shuttle.model.WechatAccessTokenResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WechatAccessTokenResponseParserTest {
    private WechatAccessTokenResponseParser parser;

    @BeforeEach
    void setUp() {
        parser = new WechatAccessTokenResponseParser();
    }

    @Test
    void parseReturnsTokenAndExpiry() throws IOException {
        WechatAccessTokenResult result = parser.parse("{\"access_token\":\"token-1\",\"expires_in\":7200}");

        assertEquals("token-1", result.accessToken());
        assertEquals(7200, result.expiresInSeconds());
    }

    @Test
    void parseRejectsWechatErrorWithoutExposingSecretPayload() {
        assertThrows(WechatServiceException.class,
                () -> parser.parse("{\"errcode\":40013,\"errmsg\":\"invalid appid\"}"));
    }
}
