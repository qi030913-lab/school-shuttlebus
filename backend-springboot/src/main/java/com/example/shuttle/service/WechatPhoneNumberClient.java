package com.example.shuttle.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class WechatPhoneNumberClient {
    private static final String PHONE_NUMBER_URL =
            "https://api.weixin.qq.com/wxa/business/getuserphonenumber?access_token=";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public WechatPhoneNumberClient() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), new ObjectMapper());
    }

    WechatPhoneNumberClient(HttpClient httpClient, ObjectMapper objectMapper) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public String requestPhoneNumberPayload(String accessToken, String phoneCode, String openId)
            throws IOException, InterruptedException {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("code", phoneCode);
        if (openId != null && !openId.isBlank()) {
            payload.put("openid", openId);
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(PHONE_NUMBER_URL + URLEncoder.encode(accessToken, StandardCharsets.UTF_8)))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(payload),
                        StandardCharsets.UTF_8
                ))
                .build();
        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("微信手机号接口 HTTP 状态异常");
        }
        return response.body();
    }
}
