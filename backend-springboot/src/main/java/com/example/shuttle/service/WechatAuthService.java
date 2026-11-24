package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.model.WxCode2SessionResult;
import com.example.shuttle.exception.WechatServiceException;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class WechatAuthService {
    private static final String CODE_REQUIRED_MESSAGE = "code 不能为空";
    private static final String CONFIG_MISSING_MESSAGE =
            "Wechat miniapp appId/secret is not configured while mock login is disabled";
    private static final String CALL_INTERRUPTED_PREFIX = "调用微信登录接口被中断: ";
    private static final String CALL_FAILED_PREFIX = "调用微信登录接口失败: ";

    private final WechatMiniAppProperties properties;
    private final WechatCode2SessionClient wechatCode2SessionClient;
    private final WechatCode2SessionResponseParser responseParser;
    private final WechatMockIdentityFactory wechatMockIdentityFactory;

    public WechatAuthService(WechatMiniAppProperties properties,
                             WechatCode2SessionClient wechatCode2SessionClient,
                             WechatCode2SessionResponseParser responseParser,
                             WechatMockIdentityFactory wechatMockIdentityFactory) {
        this.properties = properties;
        this.wechatCode2SessionClient = wechatCode2SessionClient;
        this.responseParser = responseParser;
        this.wechatMockIdentityFactory = wechatMockIdentityFactory;
    }

    public WxCode2SessionResult codeToSession(String code, String mockIdentityHint) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException(CODE_REQUIRED_MESSAGE);
        }
        if (properties.isMockLoginEnabled()) {
            if (mockIdentityHint == null || mockIdentityHint.isBlank()) {
                throw new IllegalArgumentException("mock identity 不能为空");
            }
            return wechatMockIdentityFactory.buildMockResult(mockIdentityHint.trim());
        }
        if (isBlank(properties.getAppId()) || isBlank(properties.getSecret())) {
            throw new WechatServiceException(CONFIG_MISSING_MESSAGE);
        }
        try {
            String payload = wechatCode2SessionClient.requestSessionPayload(properties, code);
            return responseParser.parse(payload);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new WechatServiceException(CALL_INTERRUPTED_PREFIX + ex.getMessage(), ex);
        } catch (IOException ex) {
            throw new WechatServiceException(CALL_FAILED_PREFIX + ex.getMessage(), ex);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
