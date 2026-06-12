package com.example.shuttle.service;

import com.example.shuttle.dto.DriverWxLoginRequest;
import com.example.shuttle.dto.LocationUploadRequest;
import org.springframework.stereotype.Service;

@Service
public class DriverRequestValidator {
    private static final String WX_LOGIN_REQUIRED_MESSAGE =
            "\u0063\u006f\u0064\u0065\u3001\u53f8\u673a\u59d3\u540d\u3001\u8f66\u8f86\u7f16\u53f7\u3001\u7ebf\u8def\u4e0d\u80fd\u4e3a\u7a7a";
    private static final String LOCATION_REQUEST_REQUIRED_MESSAGE =
            "\u4f4d\u7f6e\u4e0a\u62a5\u53c2\u6570\u4e0d\u80fd\u4e3a\u7a7a";
    private static final String LATITUDE_INVALID_MESSAGE =
            "\u7eac\u5ea6\u5fc5\u987b\u5728 -90 \u5230 90 \u4e4b\u95f4";
    private static final String LONGITUDE_INVALID_MESSAGE =
            "\u7ecf\u5ea6\u5fc5\u987b\u5728 -180 \u5230 180 \u4e4b\u95f4";
    private static final String SPEED_INVALID_MESSAGE =
            "\u901f\u5ea6\u4e0d\u80fd\u4e3a\u8d1f\u6570";

    public void validateWxLoginRequest(DriverWxLoginRequest request) {
        if (request == null
                || isBlank(request.getDriverName())
                || isBlank(request.getVehicleId())
                || isBlank(request.getRouteId())
                || isBlank(request.getCode())) {
            throw new IllegalArgumentException(WX_LOGIN_REQUIRED_MESSAGE);
        }
    }

    public void validateLocationUploadRequest(LocationUploadRequest request) {
        if (request == null) {
            throw new IllegalArgumentException(LOCATION_REQUEST_REQUIRED_MESSAGE);
        }

        Double latitude = request.getLatitude();
        if (latitude == null || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException(LATITUDE_INVALID_MESSAGE);
        }

        Double longitude = request.getLongitude();
        if (longitude == null || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException(LONGITUDE_INVALID_MESSAGE);
        }

        Double speed = request.getSpeed();
        if (speed != null && speed < 0) {
            throw new IllegalArgumentException(SPEED_INVALID_MESSAGE);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
