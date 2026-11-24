package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.exception.WechatAccessTokenInvalidException;
import com.example.shuttle.exception.WechatPhoneAuthorizationException;
import com.example.shuttle.exception.WechatServiceException;
import com.example.shuttle.model.WechatPhoneNumberResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;

@Service
public class WechatPhoneNumberService {
    private static final String MOCK_PHONE_CODE_PREFIX = "mock-phone:";
    private static final long MAX_WATERMARK_AGE_SECONDS = 360;
    private static final long MAX_CLOCK_SKEW_SECONDS = 60;

    private final WechatMiniAppProperties properties;
    private final WechatAccessTokenService accessTokenService;
    private final WechatPhoneNumberClient client;
    private final WechatPhoneNumberResponseParser responseParser;
    private final Clock clock;
    private final DriverLoginDiagnosticsService diagnosticsService;

    @Autowired
    public WechatPhoneNumberService(WechatMiniAppProperties properties,
                                    WechatAccessTokenService accessTokenService,
                                    WechatPhoneNumberClient client,
                                    WechatPhoneNumberResponseParser responseParser,
                                    DriverLoginDiagnosticsService diagnosticsService) {
        this(properties, accessTokenService, client, responseParser, diagnosticsService, Clock.systemUTC());
    }

    WechatPhoneNumberService(WechatMiniAppProperties properties,
                             WechatAccessTokenService accessTokenService,
                             WechatPhoneNumberClient client,
                             WechatPhoneNumberResponseParser responseParser,
                             DriverLoginDiagnosticsService diagnosticsService,
                             Clock clock) {
        this.properties = properties;
        this.accessTokenService = accessTokenService;
        this.client = client;
        this.responseParser = responseParser;
        this.diagnosticsService = diagnosticsService;
        this.clock = clock;
    }

    public WechatPhoneNumberResult getPhoneNumber(String phoneCode, String openId) {
        if (phoneCode == null || phoneCode.isBlank()) {
            throw new WechatPhoneAuthorizationException("手机号授权信息不能为空");
        }
        if (properties.isMockLoginEnabled()) {
            return buildMockResult(phoneCode.trim());
        }

        String token = accessTokenService.getAccessToken();
        try {
            return validate(requestAndParse(token, phoneCode.trim(), openId));
        } catch (WechatAccessTokenInvalidException ex) {
            accessTokenService.invalidate(token);
            String refreshedToken = accessTokenService.getAccessToken();
            try {
                return validate(requestAndParse(refreshedToken, phoneCode.trim(), openId));
            } catch (WechatAccessTokenInvalidException retryFailure) {
                throw new WechatServiceException("微信接口调用凭据刷新后仍不可用", retryFailure);
            }
        }
    }

    private WechatPhoneNumberResult requestAndParse(String token, String phoneCode, String openId) {
        diagnosticsService.recordWechatPhoneApiAttempt();
        try {
            WechatPhoneNumberResult result = responseParser.parse(
                    client.requestPhoneNumberPayload(token, phoneCode, openId)
            );
            diagnosticsService.recordWechatPhoneApiSuccess();
            return result;
        } catch (InterruptedException ex) {
            diagnosticsService.recordWechatPhoneApiFailure();
            Thread.currentThread().interrupt();
            throw new WechatServiceException("调用微信手机号接口被中断", ex);
        } catch (IOException ex) {
            diagnosticsService.recordWechatPhoneApiFailure();
            throw new WechatServiceException("调用微信手机号接口失败", ex);
        } catch (RuntimeException ex) {
            diagnosticsService.recordWechatPhoneApiFailure();
            throw ex;
        }
    }

    private WechatPhoneNumberResult validate(WechatPhoneNumberResult result) {
        if (properties.getAppId() == null || !properties.getAppId().equals(result.watermarkAppId())) {
            throw new WechatPhoneAuthorizationException("手机号授权所属小程序不一致");
        }
        Instant operationTime = Instant.ofEpochSecond(result.watermarkTimestamp());
        long age = clock.instant().getEpochSecond() - operationTime.getEpochSecond();
        if (age < -MAX_CLOCK_SKEW_SECONDS || age > MAX_WATERMARK_AGE_SECONDS) {
            throw new WechatPhoneAuthorizationException("手机号授权已过期，请重新授权");
        }
        return result;
    }

    private WechatPhoneNumberResult buildMockResult(String phoneCode) {
        if (!phoneCode.startsWith(MOCK_PHONE_CODE_PREFIX)) {
            throw new WechatPhoneAuthorizationException("开发模式手机号授权码格式无效");
        }
        String purePhoneNumber = phoneCode.substring(MOCK_PHONE_CODE_PREFIX.length());
        if (!purePhoneNumber.matches("\\d{6,20}")) {
            throw new WechatPhoneAuthorizationException("开发模式手机号格式无效");
        }
        return new WechatPhoneNumberResult(
                "+86" + purePhoneNumber,
                purePhoneNumber,
                "86",
                properties.getAppId(),
                clock.instant().getEpochSecond()
        );
    }
}
