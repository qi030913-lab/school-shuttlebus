package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
public class WechatCode2SessionClient {
    private static final String CODE_TO_SESSION_URL = "https://api.weixin.qq.com/sns/jscode2session";

    private final HttpClient httpClient;

    public WechatCode2SessionClient() {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build());
    }

    WechatCode2SessionClient(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    public String requestSessionPayload(WechatMiniAppProperties properties, String code) throws IOException, InterruptedException {
        String url = CODE_TO_SESSION_URL
                + "?appid=" + encode(properties.getAppId())
                + "&secret=" + encode(properties.getSecret())
                + "&js_code=" + encode(code)
                + "&grant_type=authorization_code";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .timeout(Duration.ofSeconds(10))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return response.body();
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
