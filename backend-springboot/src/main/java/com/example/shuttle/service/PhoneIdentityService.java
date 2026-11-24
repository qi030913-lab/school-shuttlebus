package com.example.shuttle.service;

import com.example.shuttle.config.ShuttleSecurityProperties;
import com.example.shuttle.exception.WechatServiceException;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

@Service
public class PhoneIdentityService {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int MINIMUM_SECRET_LENGTH = 32;

    private final ShuttleSecurityProperties securityProperties;

    public PhoneIdentityService(ShuttleSecurityProperties securityProperties) {
        this.securityProperties = securityProperties;
    }

    public String createLookupHash(String countryCode, String purePhoneNumber) {
        String secret = securityProperties.getPhoneHmacSecret();
        if (secret == null || secret.length() < MINIMUM_SECRET_LENGTH) {
            throw new WechatServiceException("手机号登录安全密钥未配置或长度不足");
        }
        String normalizedCountryCode = normalizeDigits(countryCode, "手机号国家码无效");
        String normalizedPhone = normalizeDigits(purePhoneNumber, "手机号无效");
        String canonicalPhone = normalizedCountryCode + ":" + normalizedPhone;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(canonicalPhone.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new WechatServiceException("手机号身份摘要生成失败", ex);
        }
    }

    private String normalizeDigits(String value, String message) {
        if (value == null) {
            throw new IllegalArgumentException(message);
        }
        String normalized = value.replaceAll("\\D", "");
        if (normalized.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return normalized;
    }
}
