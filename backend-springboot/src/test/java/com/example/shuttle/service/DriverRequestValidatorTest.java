package com.example.shuttle.service;

import com.example.shuttle.dto.DriverWxLoginRequest;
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
        request.setDriverName("driver-a");
        request.setVehicleId("BUS-01");
        request.setRouteId("R1");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> driverRequestValidator.validateWxLoginRequest(request));

        assertEquals("code、司机姓名、车辆编号、线路不能为空", ex.getMessage());
    }

    @Test
    void validateWxLoginRequestAllowsCompletePayload() {
        DriverWxLoginRequest request = new DriverWxLoginRequest();
        request.setCode("wx-code");
        request.setDriverName("driver-a");
        request.setVehicleId("BUS-01");
        request.setRouteId("R1");

        assertDoesNotThrow(() -> driverRequestValidator.validateWxLoginRequest(request));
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
}
