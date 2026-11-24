package com.example.shuttle.service;

import com.example.shuttle.exception.WechatAccessTokenInvalidException;
import com.example.shuttle.exception.WechatPhoneAuthorizationException;
import com.example.shuttle.model.WechatPhoneNumberResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WechatPhoneNumberResponseParserTest {
    private WechatPhoneNumberResponseParser parser;

    @BeforeEach
    void setUp() {
        parser = new WechatPhoneNumberResponseParser();
    }

    @Test
    void parseReturnsVerifiedPhoneFields() throws IOException {
        WechatPhoneNumberResult result = parser.parse("""
                {"errcode":0,"errmsg":"ok","phone_info":{"phoneNumber":"+8613800000001",
                "purePhoneNumber":"13800000001","countryCode":"86",
                "watermark":{"timestamp":1784282400,"appid":"app-id"}}}
                """);

        assertEquals("13800000001", result.purePhoneNumber());
        assertEquals("86", result.countryCode());
        assertEquals("app-id", result.watermarkAppId());
    }

    @Test
    void parseClassifiesInvalidPhoneCodeAndAccessToken() {
        assertThrows(WechatPhoneAuthorizationException.class,
                () -> parser.parse("{\"errcode\":40029,\"errmsg\":\"invalid code\"}"));
        assertThrows(WechatAccessTokenInvalidException.class,
                () -> parser.parse("{\"errcode\":42001,\"errmsg\":\"expired token\"}"));
    }
}
