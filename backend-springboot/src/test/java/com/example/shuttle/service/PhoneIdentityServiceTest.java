package com.example.shuttle.service;

import com.example.shuttle.config.ShuttleSecurityProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PhoneIdentityServiceTest {
    @Test
    void createLookupHashNormalizesPhoneAndUsesConfiguredHmacSecret() {
        ShuttleSecurityProperties properties = new ShuttleSecurityProperties();
        properties.setPhoneHmacSecret("dev-only-phone-hmac-secret-change-me");
        PhoneIdentityService service = new PhoneIdentityService(properties);

        assertEquals(
                "e915e38f45cca4db59ad815c2039ddc81537c7819d67b9fd8b6954f3057092db",
                service.createLookupHash("+86", "138 0000 0001")
        );
    }

    @Test
    void createLookupHashFailsWhenSecretIsMissingOrTooShort() {
        ShuttleSecurityProperties properties = new ShuttleSecurityProperties();
        properties.setPhoneHmacSecret("short");

        assertThrows(IllegalStateException.class,
                () -> new PhoneIdentityService(properties).createLookupHash("86", "13800000001"));
    }
}
