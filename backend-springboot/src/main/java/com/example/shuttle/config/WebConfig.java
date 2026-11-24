package com.example.shuttle.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private static final List<String> DEFAULT_ALLOWED_ORIGIN_PATTERNS = List.of("https://servicewechat.com");

    private final ShuttleSecurityProperties shuttleSecurityProperties;

    public WebConfig(ShuttleSecurityProperties shuttleSecurityProperties) {
        this.shuttleSecurityProperties = shuttleSecurityProperties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        List<String> allowedOriginPatterns = shuttleSecurityProperties.getApiAllowedOriginPatterns().isEmpty()
                ? DEFAULT_ALLOWED_ORIGIN_PATTERNS
                : shuttleSecurityProperties.getApiAllowedOriginPatterns();
        registry.addMapping("/**")
                .allowedOriginPatterns(allowedOriginPatterns.toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }
}
