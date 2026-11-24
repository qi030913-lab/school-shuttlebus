package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

@Component
public class WechatAccessTokenClient {
    private static final URI STABLE_TOKEN_URI = URI.create("https://api.weixin.qq.com/cgi-bin/stable_token");

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public WechatAccessTokenClient() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), new ObjectMapper());
    }

    WechatAccessTokenClient(HttpClient httpClient, ObjectMapper objectMapper) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public String requestAccessTokenPayload(WechatMiniAppProperties properties, boolean forceRefresh)
            throws IOException, InterruptedException {
        String body = objectMapper.writeValueAsString(Map.of(
                "grant_type", "client_credential",
                "appid", properties.getAppId(),
                "secret", properties.getSecret(),
                "force_refresh", forceRefresh
        ));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(STABLE_TOKEN_URI)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("微信 Access Token 接口 HTTP 状态异常");
        }
        return response.body();
    }
}
