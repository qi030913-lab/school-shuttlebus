package com.example.shuttle.service;

import com.example.shuttle.dto.DriverWxLoginRequest;
import com.example.shuttle.dto.DriverPhoneLoginRequest;
import com.example.shuttle.dto.LocationUploadRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DriverRequestValidatorTest {
    private DriverRequestValidator driverRequestValidator;

    @BeforeEach
    void setUp() {
        driverRequestValidator = new DriverRequestValidator();
    }

    @Test
    void validateWxLoginRequestThrowsWhenRequiredFieldIsBlank() {
        DriverWxLoginRequest request = new DriverWxLoginRequest();
        request.setCode("");
        request.setVehicleId("BUS-01");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validateWxLoginRequest(request));

        assertEquals("code、车辆编号不能为空", ex.getMessage());
    }

    @Test
    void validateWxLoginRequestAllowsCompletePayload() {
        DriverWxLoginRequest request = new DriverWxLoginRequest();
        request.setCode("wx-code");
        request.setVehicleId("BUS-01");

        assertDoesNotThrow(() -> driverRequestValidator.validateWxLoginRequest(request));
    }

    @Test
    void validateWxLoginRequestRejectsOversizedFields() {
        DriverWxLoginRequest request = new DriverWxLoginRequest();
        request.setCode("x".repeat(257));
        request.setVehicleId("BUS-01");

        assertEquals("登录参数长度超过限制", assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validateWxLoginRequest(request)).getMessage());
    }

    @Test
    void validatePhoneLoginRequestRequiresBothWechatCodes() {
        DriverPhoneLoginRequest request = new DriverPhoneLoginRequest();
        request.setLoginCode("login-code");

        assertEquals("微信登录凭证和手机号授权凭证不能为空", assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validatePhoneLoginRequest(request)).getMessage());
    }

    @Test
    void validatePhoneLoginRequestAcceptsCompletePayloadAndRejectsOversizedCode() {
        DriverPhoneLoginRequest request = new DriverPhoneLoginRequest();
        request.setLoginCode("login-code");
        request.setPhoneCode("phone-code");
        assertDoesNotThrow(() -> driverRequestValidator.validatePhoneLoginRequest(request));

        request.setPhoneCode("x".repeat(257));
        assertEquals("登录参数长度超过限制", assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validatePhoneLoginRequest(request)).getMessage());
    }

    @Test
    void validateLocationUploadRequestThrowsWhenLatitudeIsInvalid() {
        LocationUploadRequest request = new LocationUploadRequest();
        request.setLatitude(100.0);
        request.setLongitude(117.123456);
        request.setSpeed(8.5);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validateLocationUploadRequest(request));

        assertEquals("纬度必须在 -90 到 90 之间", ex.getMessage());
    }

    @Test
    void validateLocationUploadRequestThrowsWhenSpeedIsNegative() {
        LocationUploadRequest request = new LocationUploadRequest();
        request.setLatitude(36.123456);
        request.setLongitude(117.123456);
        request.setSpeed(-1.0);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validateLocationUploadRequest(request));

        assertEquals("速度不能为负数", ex.getMessage());
    }

    @Test
    void validateLocationUploadRequestRejectsNonFiniteAndUnrealisticSpeed() {
        LocationUploadRequest nonFinite = new LocationUploadRequest();
        nonFinite.setLatitude(Double.NaN);
        nonFinite.setLongitude(117.123456);
        assertEquals("位置上报数值格式不正确", assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validateLocationUploadRequest(nonFinite)).getMessage());

        LocationUploadRequest tooFast = new LocationUploadRequest();
        tooFast.setLatitude(36.123456);
        tooFast.setLongitude(117.123456);
        tooFast.setSpeed(101D);
        assertEquals("速度超过允许范围", assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validateLocationUploadRequest(tooFast)).getMessage());
    }
}
