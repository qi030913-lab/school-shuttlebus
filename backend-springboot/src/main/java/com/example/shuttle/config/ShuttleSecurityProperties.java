package com.example.shuttle.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@ConfigurationProperties(prefix = "shuttle.security")
public class ShuttleSecurityProperties {
    private boolean debugEndpointsEnabled = false;
    private boolean legacyDriverLoginEnabled = false;
    private String debugAccessToken;
    private String phoneHmacSecret;
    private List<String> apiAllowedOriginPatterns = new ArrayList<>();
    private List<String> websocketAllowedOriginPatterns = new ArrayList<>();

    public boolean isDebugEndpointsEnabled() {
        return debugEndpointsEnabled;
    }

    public void setDebugEndpointsEnabled(boolean debugEndpointsEnabled) {
        this.debugEndpointsEnabled = debugEndpointsEnabled;
    }

    public String getDebugAccessToken() {
        return debugAccessToken;
    }

    public void setDebugAccessToken(String debugAccessToken) {
        this.debugAccessToken = debugAccessToken;
    }

    public boolean isLegacyDriverLoginEnabled() {
        return legacyDriverLoginEnabled;
    }

    public void setLegacyDriverLoginEnabled(boolean legacyDriverLoginEnabled) {
        this.legacyDriverLoginEnabled = legacyDriverLoginEnabled;
    }

    public String getPhoneHmacSecret() {
        return phoneHmacSecret;
    }

    public void setPhoneHmacSecret(String phoneHmacSecret) {
        this.phoneHmacSecret = phoneHmacSecret;
    }

    public List<String> getApiAllowedOriginPatterns() {
        return apiAllowedOriginPatterns;
    }

    public void setApiAllowedOriginPatterns(List<String> apiAllowedOriginPatterns) {
        this.apiAllowedOriginPatterns = apiAllowedOriginPatterns;
    }

    public List<String> getWebsocketAllowedOriginPatterns() {
        return websocketAllowedOriginPatterns;
    }

    public void setWebsocketAllowedOriginPatterns(List<String> websocketAllowedOriginPatterns) {
        this.websocketAllowedOriginPatterns = websocketAllowedOriginPatterns;
    }
}
