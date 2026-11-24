package com.example.shuttle.controller;

import com.example.shuttle.config.ShuttleSecurityProperties;
import com.example.shuttle.dto.DriverPhoneLoginRequest;
import com.example.shuttle.dto.DriverWxLoginRequest;
import com.example.shuttle.dto.LocationUploadRequest;
import com.example.shuttle.exception.DriverAccountAccessException;
import com.example.shuttle.exception.DriverAccountConflictException;
import com.example.shuttle.exception.TripStateException;
import com.example.shuttle.exception.WechatPhoneAuthorizationException;
import com.example.shuttle.exception.WechatLoginAuthorizationException;
import com.example.shuttle.exception.WechatServiceException;
import com.example.shuttle.model.ApiResponse;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.DriverLoginResult;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.model.WxCode2SessionResult;
import com.example.shuttle.model.WechatPhoneNumberResult;
import com.example.shuttle.service.DriverAccountService;
import com.example.shuttle.service.DriverIdentityService;
import com.example.shuttle.service.DriverRequestValidator;
import com.example.shuttle.service.DriverLoginDiagnosticsService;
import com.example.shuttle.service.PhoneIdentityService;
import com.example.shuttle.service.UserQueryService;
import com.example.shuttle.service.VehicleLocationService;
import com.example.shuttle.service.VehicleUpdatePushService;
import com.example.shuttle.service.WechatAuthService;
import com.example.shuttle.service.WechatPhoneNumberService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/driver")
public class DriverController {
    private static final String LOGIN_SUCCESS_MESSAGE = "\u767b\u5f55\u6210\u529f";
    private static final String START_TRIP_SUCCESS_MESSAGE = "\u5df2\u53d1\u8f66";
    private static final String STOP_TRIP_SUCCESS_MESSAGE = "\u5df2\u6536\u8f66";
    private static final String LOCATION_UPDATED_SUCCESS_MESSAGE = "\u4f4d\u7f6e\u5df2\u66f4\u65b0";
    private static final String LOGOUT_SUCCESS_MESSAGE = "已退出登录";

    private final VehicleLocationService vehicleLocationService;
    private final VehicleUpdatePushService vehicleUpdatePushService;
    private final DriverAccountService driverAccountService;
    private final DriverIdentityService driverIdentityService;
    private final DriverRequestValidator driverRequestValidator;
    private final UserQueryService userQueryService;
    private final WechatAuthService wechatAuthService;
    private final WechatPhoneNumberService wechatPhoneNumberService;
    private final PhoneIdentityService phoneIdentityService;
    private final ShuttleSecurityProperties securityProperties;
    private final DriverLoginDiagnosticsService driverLoginDiagnosticsService;

    public DriverController(VehicleLocationService vehicleLocationService,
                            VehicleUpdatePushService vehicleUpdatePushService,
                            DriverAccountService driverAccountService,
                            DriverIdentityService driverIdentityService,
                            DriverRequestValidator driverRequestValidator,
                            UserQueryService userQueryService,
                            WechatAuthService wechatAuthService,
                            WechatPhoneNumberService wechatPhoneNumberService,
                            PhoneIdentityService phoneIdentityService,
                            ShuttleSecurityProperties securityProperties,
                            DriverLoginDiagnosticsService driverLoginDiagnosticsService) {
        this.vehicleLocationService = vehicleLocationService;
        this.vehicleUpdatePushService = vehicleUpdatePushService;
        this.driverAccountService = driverAccountService;
        this.driverIdentityService = driverIdentityService;
        this.driverRequestValidator = driverRequestValidator;
        this.userQueryService = userQueryService;
        this.wechatAuthService = wechatAuthService;
        this.wechatPhoneNumberService = wechatPhoneNumberService;
        this.phoneIdentityService = phoneIdentityService;
        this.securityProperties = securityProperties;
        this.driverLoginDiagnosticsService = driverLoginDiagnosticsService;
    }

    @PostMapping("/phone-login")
    public ResponseEntity<ApiResponse<DriverLoginResult>> phoneLogin(@RequestBody DriverPhoneLoginRequest request) {
        driverLoginDiagnosticsService.recordPhoneLoginAttempt();
        try {
            driverRequestValidator.validatePhoneLoginRequest(request);
            WxCode2SessionResult sessionInfo = wechatAuthService.codeToSession(
                    request.getLoginCode(),
                    request.getPhoneCode()
            );
            WechatPhoneNumberResult phoneNumber = wechatPhoneNumberService.getPhoneNumber(
                    request.getPhoneCode(),
                    sessionInfo.getOpenId()
            );
            String phoneLookupHash = phoneIdentityService.createLookupHash(
                    phoneNumber.countryCode(),
                    phoneNumber.purePhoneNumber()
            );
            DriverAccount account = driverAccountService.bindOrLoginByPhone(
                    sessionInfo.getOpenId(),
                    phoneLookupHash
            );
            var session = driverIdentityService.createOrRefreshSession(account);
            DriverLoginResult result = new DriverLoginResult();
            result.setLoginToken(session.getLoginToken());
            result.setDriver(account);
            result.setMockMode(sessionInfo.isMockMode());
            driverLoginDiagnosticsService.recordPhoneLoginSuccess();
            return ResponseEntity.ok(ApiResponse.ok(LOGIN_SUCCESS_MESSAGE, result));
        } catch (RuntimeException ex) {
            driverLoginDiagnosticsService.recordPhoneLoginFailure();
            throw ex;
        }
    }

    @PostMapping("/wx-login")
    public ResponseEntity<ApiResponse<DriverLoginResult>> wxLogin(@RequestBody DriverWxLoginRequest request) {
        if (!securityProperties.isLegacyDriverLoginEnabled()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        driverRequestValidator.validateWxLoginRequest(request);
        WxCode2SessionResult sessionInfo = wechatAuthService.codeToSession(request.getCode(), request.getVehicleId());
        DriverAccount account = driverAccountService.bindOrLoginByOpenId(
                sessionInfo.getOpenId(),
                request.getVehicleId(),
                request.getPairingCode()
        );
        var session = driverIdentityService.createOrRefreshSession(account);
        DriverLoginResult result = new DriverLoginResult();
        result.setLoginToken(session.getLoginToken());
        result.setDriver(account);
        result.setMockMode(sessionInfo.isMockMode());
        return ResponseEntity.ok(ApiResponse.ok(LOGIN_SUCCESS_MESSAGE, result));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<DriverAccount>> me(HttpServletRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(driverIdentityService.requireDriverAccount(request)));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Object>> logout(HttpServletRequest request) {
        driverIdentityService.revokeSession(request);
        return ResponseEntity.ok(ApiResponse.ok(LOGOUT_SUCCESS_MESSAGE, null));
    }

    @PostMapping("/start")
    public ResponseEntity<ApiResponse<VehicleLocation>> start(HttpServletRequest servletRequest) {
        DriverAccount account = driverIdentityService.requireDriverAccount(servletRequest);
        VehicleLocation location = vehicleLocationService.startTrip(account.getVehicleId(), account.getDriverName(), account.getRouteId());
        userQueryService.invalidateOverview(location == null ? account.getRouteId() : location.getRouteId());
        vehicleUpdatePushService.pushVehicleUpdate(location);
        return ResponseEntity.ok(ApiResponse.ok(START_TRIP_SUCCESS_MESSAGE, location));
    }

    @PostMapping("/stop")
    public ResponseEntity<ApiResponse<VehicleLocation>> stop(HttpServletRequest servletRequest) {
        DriverAccount account = driverIdentityService.requireDriverAccount(servletRequest);
        VehicleLocation location = vehicleLocationService.stopTrip(account.getVehicleId());
        userQueryService.invalidateOverview(location == null ? account.getRouteId() : location.getRouteId());
        vehicleUpdatePushService.pushVehicleUpdate(location);
        return ResponseEntity.ok(ApiResponse.ok(STOP_TRIP_SUCCESS_MESSAGE, location));
    }

    @PostMapping("/location")
    public ResponseEntity<ApiResponse<VehicleLocation>> uploadLocation(@RequestBody LocationUploadRequest request,
                                                                       HttpServletRequest servletRequest) {
        driverRequestValidator.validateLocationUploadRequest(request);
        DriverAccount account = driverIdentityService.requireDriverAccount(servletRequest);
        VehicleLocation location = vehicleLocationService.updateLocation(
                account.getVehicleId(),
                account.getDriverName(),
                account.getRouteId(),
                request.getLatitude(),
                request.getLongitude(),
                request.getSpeed()
        );
        vehicleUpdatePushService.pushVehicleUpdate(location);
        return ResponseEntity.ok(ApiResponse.ok(LOCATION_UPDATED_SUCCESS_MESSAGE, location));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalState(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler(DriverAccountAccessException.class)
    public ResponseEntity<ApiResponse<Object>> handleDriverAccountAccess(DriverAccountAccessException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler(TripStateException.class)
    public ResponseEntity<ApiResponse<Object>> handleTripState(TripStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler(DriverAccountConflictException.class)
    public ResponseEntity<ApiResponse<Object>> handleDriverAccountConflict(DriverAccountConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler(WechatPhoneAuthorizationException.class)
    public ResponseEntity<ApiResponse<Object>> handleWechatPhoneAuthorization(WechatPhoneAuthorizationException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler(WechatLoginAuthorizationException.class)
    public ResponseEntity<ApiResponse<Object>> handleWechatLoginAuthorization(WechatLoginAuthorizationException ex) {
        return ResponseEntity.badRequest()
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }

    @ExceptionHandler(WechatServiceException.class)
    public ResponseEntity<ApiResponse<Object>> handleWechatService(WechatServiceException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ApiResponse<>(false, ex.getMessage(), null));
    }
}
