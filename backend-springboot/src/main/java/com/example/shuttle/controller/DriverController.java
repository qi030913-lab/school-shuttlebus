package com.example.shuttle.controller;

import com.example.shuttle.dto.DriverWxLoginRequest;
import com.example.shuttle.dto.LocationUploadRequest;
import com.example.shuttle.exception.DriverAccountConflictException;
import com.example.shuttle.exception.TripStateException;
import com.example.shuttle.model.ApiResponse;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.DriverLoginResult;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.model.WxCode2SessionResult;
import com.example.shuttle.service.DriverAccountService;
import com.example.shuttle.service.DriverIdentityService;
import com.example.shuttle.service.DriverRequestValidator;
import com.example.shuttle.service.VehicleLocationService;
import com.example.shuttle.service.VehicleUpdatePushService;
import com.example.shuttle.service.WechatAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/driver")
public class DriverController {
    private static final String LOGIN_SUCCESS_MESSAGE = "\u767b\u5f55\u6210\u529f";
    private static final String START_TRIP_SUCCESS_MESSAGE = "\u5df2\u53d1\u8f66";
    private static final String STOP_TRIP_SUCCESS_MESSAGE = "\u5df2\u6536\u8f66";
    private static final String LOCATION_UPDATED_SUCCESS_MESSAGE = "\u4f4d\u7f6e\u5df2\u66f4\u65b0";

    private final VehicleLocationService vehicleLocationService;
    private final VehicleUpdatePushService vehicleUpdatePushService;
    private final DriverAccountService driverAccountService;
    private final DriverIdentityService driverIdentityService;
    private final DriverRequestValidator driverRequestValidator;
    private final WechatAuthService wechatAuthService;

    public DriverController(VehicleLocationService vehicleLocationService,
                            VehicleUpdatePushService vehicleUpdatePushService,
                            DriverAccountService driverAccountService,
                            DriverIdentityService driverIdentityService,
                            DriverRequestValidator driverRequestValidator,
                            WechatAuthService wechatAuthService) {
        this.vehicleLocationService = vehicleLocationService;
        this.vehicleUpdatePushService = vehicleUpdatePushService;
        this.driverAccountService = driverAccountService;
        this.driverIdentityService = driverIdentityService;
        this.driverRequestValidator = driverRequestValidator;
        this.wechatAuthService = wechatAuthService;
    }

    @PostMapping("/wx-login")
    public ResponseEntity<ApiResponse<DriverLoginResult>> wxLogin(@RequestBody DriverWxLoginRequest request) {
        driverRequestValidator.validateWxLoginRequest(request);
        WxCode2SessionResult sessionInfo = wechatAuthService.codeToSession(request.getCode());
        DriverAccount account = driverAccountService.bindOrRegisterByOpenId(
                sessionInfo.getOpenId(),
                request.getDriverName(),
                request.getVehicleId(),
                request.getRouteId()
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

    @PostMapping("/start")
    public ResponseEntity<ApiResponse<VehicleLocation>> start(HttpServletRequest servletRequest) {
        DriverAccount account = driverIdentityService.requireDriverAccount(servletRequest);
        VehicleLocation location = vehicleLocationService.startTrip(account.getVehicleId(), account.getDriverName(), account.getRouteId());
        vehicleUpdatePushService.pushVehicleUpdate(location);
        return ResponseEntity.ok(ApiResponse.ok(START_TRIP_SUCCESS_MESSAGE, location));
    }

    @PostMapping("/stop")
    public ResponseEntity<ApiResponse<VehicleLocation>> stop(HttpServletRequest servletRequest) {
        DriverAccount account = driverIdentityService.requireDriverAccount(servletRequest);
        VehicleLocation location = vehicleLocationService.stopTrip(account.getVehicleId());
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
}
