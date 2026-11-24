package com.example.shuttle.service;

import com.example.shuttle.exception.WechatAccessTokenInvalidException;
import com.example.shuttle.exception.WechatPhoneAuthorizationException;
import com.example.shuttle.exception.WechatServiceException;
import com.example.shuttle.model.WechatPhoneNumberResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class WechatPhoneNumberResponseParser {
    private final ObjectMapper objectMapper;

    public WechatPhoneNumberResponseParser() {
        this(new ObjectMapper());
    }

    WechatPhoneNumberResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public WechatPhoneNumberResult parse(String payload) throws IOException {
        JsonNode root = objectMapper.readTree(payload);
        int errorCode = root.path("errcode").asInt(0);
        if (errorCode != 0) {
            if (errorCode == 40001 || errorCode == 40014 || errorCode == 42001) {
                throw new WechatAccessTokenInvalidException();
            }
            if (errorCode == 40029) {
                throw new WechatPhoneAuthorizationException("手机号授权已失效，请重新授权");
            }
            if (errorCode == 45011) {
                throw new WechatServiceException("微信手机号接口调用频繁，请稍后再试");
            }
            throw new WechatServiceException("微信手机号验证失败");
        }

        JsonNode phoneInfo = root.path("phone_info");
        String phoneNumber = phoneInfo.path("phoneNumber").asText(null);
        String purePhoneNumber = phoneInfo.path("purePhoneNumber").asText(null);
        String countryCode = phoneInfo.path("countryCode").asText(null);
        JsonNode watermark = phoneInfo.path("watermark");
        String watermarkAppId = watermark.path("appid").asText(null);
        long watermarkTimestamp = watermark.path("timestamp").asLong(0);
        if (phoneNumber == null || purePhoneNumber == null || countryCode == null
                || watermarkAppId == null || watermarkTimestamp <= 0) {
            throw new WechatServiceException("微信手机号响应不完整");
        }
        return new WechatPhoneNumberResult(
                phoneNumber,
                purePhoneNumber,
                countryCode,
                watermarkAppId,
                watermarkTimestamp
        );
    }
}
