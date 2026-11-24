package com.example.shuttle.service;

import com.example.shuttle.dto.DriverWxLoginRequest;
import com.example.shuttle.dto.DriverPhoneLoginRequest;
import com.example.shuttle.dto.LocationUploadRequest;
import org.springframework.stereotype.Service;

@Service
public class DriverRequestValidator {
    private static final String WX_LOGIN_REQUIRED_MESSAGE =
            "\u0063\u006f\u0064\u0065\u3001\u8f66\u8f86\u7f16\u53f7\u4e0d\u80fd\u4e3a\u7a7a";
    private static final String LOCATION_REQUEST_REQUIRED_MESSAGE =
            "\u4f4d\u7f6e\u4e0a\u62a5\u53c2\u6570\u4e0d\u80fd\u4e3a\u7a7a";
    private static final String LATITUDE_INVALID_MESSAGE =
            "\u7eac\u5ea6\u5fc5\u987b\u5728 -90 \u5230 90 \u4e4b\u95f4";
    private static final String LONGITUDE_INVALID_MESSAGE =
            "\u7ecf\u5ea6\u5fc5\u987b\u5728 -180 \u5230 180 \u4e4b\u95f4";
    private static final String SPEED_INVALID_MESSAGE =
            "\u901f\u5ea6\u4e0d\u80fd\u4e3a\u8d1f\u6570";
    private static final String LOCATION_NUMBER_INVALID_MESSAGE =
            "位置上报数值格式不正确";
    private static final String SPEED_TOO_HIGH_MESSAGE =
            "速度超过允许范围";
    private static final double MAX_SPEED_METERS_PER_SECOND = 100D;
    private static final int MAX_WECHAT_CODE_LENGTH = 256;
    private static final int MAX_VEHICLE_ID_LENGTH = 32;
    private static final int MAX_PAIRING_CODE_LENGTH = 256;

    public void validatePhoneLoginRequest(DriverPhoneLoginRequest request) {
        if (request == null || isBlank(request.getLoginCode()) || isBlank(request.getPhoneCode())) {
            throw new IllegalArgumentException("微信登录凭证和手机号授权凭证不能为空");
        }
        if (request.getLoginCode().length() > MAX_WECHAT_CODE_LENGTH
                || request.getPhoneCode().length() > MAX_WECHAT_CODE_LENGTH) {
            throw new IllegalArgumentException("登录参数长度超过限制");
        }
    }

    public void validateWxLoginRequest(DriverWxLoginRequest request) {
        if (request == null
                || isBlank(request.getVehicleId())
                || isBlank(request.getCode())) {
            throw new IllegalArgumentException(WX_LOGIN_REQUIRED_MESSAGE);
        }
        if (request.getCode().length() > MAX_WECHAT_CODE_LENGTH
                || request.getVehicleId().length() > MAX_VEHICLE_ID_LENGTH
                || (request.getPairingCode() != null
                    && request.getPairingCode().length() > MAX_PAIRING_CODE_LENGTH)) {
            throw new IllegalArgumentException("登录参数长度超过限制");
        }
    }

    public void validateLocationUploadRequest(LocationUploadRequest request) {
        if (request == null) {
            throw new IllegalArgumentException(LOCATION_REQUEST_REQUIRED_MESSAGE);
        }

        Double latitude = request.getLatitude();
        if (latitude == null || !Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            if (latitude != null && !Double.isFinite(latitude)) {
                throw new IllegalArgumentException(LOCATION_NUMBER_INVALID_MESSAGE);
            }
            throw new IllegalArgumentException(LATITUDE_INVALID_MESSAGE);
        }

        Double longitude = request.getLongitude();
        if (longitude == null || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            if (longitude != null && !Double.isFinite(longitude)) {
                throw new IllegalArgumentException(LOCATION_NUMBER_INVALID_MESSAGE);
            }
            throw new IllegalArgumentException(LONGITUDE_INVALID_MESSAGE);
        }

        Double speed = request.getSpeed();
        if (speed != null && !Double.isFinite(speed)) {
            throw new IllegalArgumentException(LOCATION_NUMBER_INVALID_MESSAGE);
        }
        if (speed != null && speed < 0) {
            throw new IllegalArgumentException(SPEED_INVALID_MESSAGE);
        }
        if (speed != null && speed > MAX_SPEED_METERS_PER_SECOND) {
            throw new IllegalArgumentException(SPEED_TOO_HIGH_MESSAGE);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
