package com.example.shuttle.service;

import com.example.shuttle.model.WxCode2SessionResult;
import com.example.shuttle.exception.WechatLoginAuthorizationException;
import com.example.shuttle.exception.WechatServiceException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class WechatCode2SessionResponseParser {
    private static final String WECHAT_LOGIN_FAILED_MESSAGE = "微信登录失败";

    private final ObjectMapper objectMapper;

    public WechatCode2SessionResponseParser() {
        this(new ObjectMapper());
    }

    WechatCode2SessionResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public WxCode2SessionResult parse(String payload) throws IOException {
        JsonNode root = objectMapper.readTree(payload);
        if (root.hasNonNull("errcode") && root.get("errcode").asInt() != 0) {
            int errorCode = root.get("errcode").asInt();
            String message = root.path("errmsg").asText(WECHAT_LOGIN_FAILED_MESSAGE);
            if (errorCode == 40029) {
                throw new WechatLoginAuthorizationException("微信登录凭证已失效，请重试");
            }
            throw new WechatServiceException(WECHAT_LOGIN_FAILED_MESSAGE + ": " + message);
        }

        String openId = root.path("openid").asText(null);
        if (openId == null || openId.isBlank()) {
            throw new WechatServiceException(WECHAT_LOGIN_FAILED_MESSAGE + ": 未返回 openid");
        }

        WxCode2SessionResult result = new WxCode2SessionResult();
        result.setOpenId(openId);
        result.setSessionKey(root.path("session_key").asText(null));
        result.setMockMode(false);
        return result;
    }
}
