package com.example.shuttle.service;

import com.example.shuttle.exception.WechatServiceException;
import com.example.shuttle.model.WechatAccessTokenResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class WechatAccessTokenResponseParser {
    private final ObjectMapper objectMapper;

    public WechatAccessTokenResponseParser() {
        this(new ObjectMapper());
    }

    WechatAccessTokenResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public WechatAccessTokenResult parse(String payload) throws IOException {
        JsonNode root = objectMapper.readTree(payload);
        if (root.path("errcode").asInt(0) != 0) {
            throw new WechatServiceException("获取微信接口调用凭据失败");
        }
        String accessToken = root.path("access_token").asText(null);
        long expiresIn = root.path("expires_in").asLong(0);
        if (accessToken == null || accessToken.isBlank() || expiresIn <= 0) {
            throw new WechatServiceException("微信接口调用凭据响应不完整");
        }
        return new WechatAccessTokenResult(accessToken, expiresIn);
    }
}
