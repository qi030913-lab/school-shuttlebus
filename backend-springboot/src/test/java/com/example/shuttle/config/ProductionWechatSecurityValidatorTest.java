package com.example.shuttle.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductionWechatSecurityValidatorTest {
    private WechatMiniAppProperties wechatProperties;
    private ShuttleSecurityProperties securityProperties;

    @BeforeEach
    void setUp() {
        wechatProperties = new WechatMiniAppProperties();
        wechatProperties.setAppId("wx-production-app-id");
        wechatProperties.setSecret("production-secret");
        wechatProperties.setMockLoginEnabled(false);
        securityProperties = new ShuttleSecurityProperties();
        securityProperties.setPhoneHmacSecret("production-phone-hmac-secret-32-chars");
        securityProperties.setLegacyDriverLoginEnabled(false);
    }

    @Test
    void validProductionConfigurationPasses() {
        assertDoesNotThrow(() -> validator().validateProductionSecurity());
    }

    @Test
    void productionRejectsMockLogin() {
        wechatProperties.setMockLoginEnabled(true);
        assertThrows(IllegalStateException.class, () -> validator().validateProductionSecurity());
    }

    @Test
    void productionRequiresWechatCredentialsAndStrongPhoneHmacSecret() {
        wechatProperties.setSecret(" ");
        assertThrows(IllegalStateException.class, () -> validator().validateProductionSecurity());

        wechatProperties.setSecret("production-secret");
        securityProperties.setPhoneHmacSecret("too-short");
        assertThrows(IllegalStateException.class, () -> validator().validateProductionSecurity());
    }

    private ProductionWechatSecurityValidator validator() {
        return new ProductionWechatSecurityValidator(wechatProperties, securityProperties);
    }
}
