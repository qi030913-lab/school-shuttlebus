package com.example.shuttle.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class ProductionWechatSecurityValidator {
    private static final int MINIMUM_PHONE_HMAC_SECRET_LENGTH = 32;

    private final WechatMiniAppProperties wechatProperties;
    private final ShuttleSecurityProperties securityProperties;

    public ProductionWechatSecurityValidator(WechatMiniAppProperties wechatProperties,
                                              ShuttleSecurityProperties securityProperties) {
        this.wechatProperties = wechatProperties;
        this.securityProperties = securityProperties;
    }

    @PostConstruct
    void validateProductionSecurity() {
        if (wechatProperties.isMockLoginEnabled()) {
            throw new IllegalStateException("生产环境禁止启用微信 Mock 登录");
        }
        if (isBlank(wechatProperties.getAppId()) || isBlank(wechatProperties.getSecret())) {
            throw new IllegalStateException("生产环境必须配置微信小程序 AppID 和密钥");
        }
        String phoneHmacSecret = securityProperties.getPhoneHmacSecret();
        if (phoneHmacSecret == null || phoneHmacSecret.length() < MINIMUM_PHONE_HMAC_SECRET_LENGTH) {
            throw new IllegalStateException("生产环境手机号 HMAC 密钥长度不能少于 32 位");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
