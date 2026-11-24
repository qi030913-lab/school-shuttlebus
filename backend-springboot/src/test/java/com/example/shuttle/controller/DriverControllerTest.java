package com.example.shuttle.controller;

import com.example.shuttle.config.ShuttleSecurityProperties;
import com.example.shuttle.exception.DriverAccountAccessException;
import com.example.shuttle.exception.DriverAccountConflictException;
import com.example.shuttle.exception.TripStateException;
import com.example.shuttle.exception.WechatPhoneAuthorizationException;
import com.example.shuttle.exception.WechatServiceException;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.DriverSession;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DriverController.class)
class DriverControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private VehicleLocationService vehicleLocationService;

    @MockBean
    private VehicleUpdatePushService vehicleUpdatePushService;

    @MockBean
    private DriverAccountService driverAccountService;

    @MockBean
    private DriverIdentityService driverIdentityService;

    @MockBean
    private DriverRequestValidator driverRequestValidator;

    @MockBean
    private UserQueryService userQueryService;

    @MockBean
    private WechatAuthService wechatAuthService;

    @MockBean
    private ShuttleSecurityProperties shuttleSecurityProperties;

    @MockBean
    private WechatPhoneNumberService wechatPhoneNumberService;

    @MockBean
    private PhoneIdentityService phoneIdentityService;

    @MockBean
    private DriverLoginDiagnosticsService driverLoginDiagnosticsService;

    @BeforeEach
    void enableLegacyLoginForExistingControllerTests() {
        when(shuttleSecurityProperties.isLegacyDriverLoginEnabled()).thenReturn(true);
    }

    @Test
    void phoneLoginReturnsTokenAndDoesNotExposeSensitiveDriverFields() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-phone");
        WechatPhoneNumberResult phone = new WechatPhoneNumberResult(
                "+8613800000001", "13800000001", "86", "app-id", 1784282400
        );
        DriverAccount account = driverAccount("openid-phone", "driver-a", "BUS-01", "R1");
        account.setPhone("138****0001");
        account.setPhoneLookupHash("phone-hash");
        DriverSession session = driverSession("token-phone-1234567890abcdef", "openid-phone", "BUS-01");

        when(wechatAuthService.codeToSession("login-code", "phone-code")).thenReturn(sessionInfo);
        when(wechatPhoneNumberService.getPhoneNumber("phone-code", "openid-phone")).thenReturn(phone);
        when(phoneIdentityService.createLookupHash("86", "13800000001")).thenReturn("phone-hash");
        when(driverAccountService.bindOrLoginByPhone("openid-phone", "phone-hash")).thenReturn(account);
        when(driverIdentityService.createOrRefreshSession(account)).thenReturn(session);

        mockMvc.perform(post("/api/driver/phone-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginCode":"login-code","phoneCode":"phone-code"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loginToken").value("token-phone-1234567890abcdef"))
                .andExpect(jsonPath("$.data.driver.vehicleId").value("BUS-01"))
                .andExpect(jsonPath("$.data.driver.openId").doesNotExist())
                .andExpect(jsonPath("$.data.driver.phone").doesNotExist())
                .andExpect(jsonPath("$.data.driver.phoneLookupHash").doesNotExist());

        verify(driverLoginDiagnosticsService).recordPhoneLoginAttempt();
        verify(driverLoginDiagnosticsService).recordPhoneLoginSuccess();
    }

    @Test
    void phoneLoginRejectsMissingCodesBeforeCallingWechat() throws Exception {
        doThrow(new IllegalArgumentException("微信登录凭证和手机号授权凭证不能为空"))
                .when(driverRequestValidator).validatePhoneLoginRequest(any());

        mockMvc.perform(post("/api/driver/phone-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginCode\":\"\",\"phoneCode\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("微信登录凭证和手机号授权凭证不能为空"));

        verify(wechatAuthService, never()).codeToSession(anyString(), anyString());
    }

    @Test
    void phoneLoginMapsAuthorizationAndWechatProviderFailures() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-phone");
        when(wechatAuthService.codeToSession("login-code", "invalid-code")).thenReturn(sessionInfo);
        when(wechatPhoneNumberService.getPhoneNumber("invalid-code", "openid-phone"))
                .thenThrow(new WechatPhoneAuthorizationException("手机号授权已失效，请重新授权"));

        mockMvc.perform(post("/api/driver/phone-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginCode\":\"login-code\",\"phoneCode\":\"invalid-code\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("手机号授权已失效，请重新授权"));

        when(wechatAuthService.codeToSession("login-code", "provider-error")).thenReturn(sessionInfo);
        when(wechatPhoneNumberService.getPhoneNumber("provider-error", "openid-phone"))
                .thenThrow(new WechatServiceException("调用微信手机号接口失败"));
        mockMvc.perform(post("/api/driver/phone-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginCode\":\"login-code\",\"phoneCode\":\"provider-error\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("调用微信手机号接口失败"));
    }

    @Test
    void phoneLoginUsesUniformForbiddenResponseForUnavailableDriverAccount() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-phone");
        WechatPhoneNumberResult phone = new WechatPhoneNumberResult(
                "+8613900000000", "13900000000", "86", "app-id", 1784282400
        );
        when(wechatAuthService.codeToSession("login-code", "phone-code")).thenReturn(sessionInfo);
        when(wechatPhoneNumberService.getPhoneNumber("phone-code", "openid-phone")).thenReturn(phone);
        when(phoneIdentityService.createLookupHash("86", "13900000000")).thenReturn("unknown-hash");
        when(driverAccountService.bindOrLoginByPhone("openid-phone", "unknown-hash"))
                .thenThrow(new DriverAccountAccessException("该手机号未登记为司机账号，请联系管理员"));

        mockMvc.perform(post("/api/driver/phone-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginCode\":\"login-code\",\"phoneCode\":\"phone-code\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("该手机号未登记为司机账号，请联系管理员"))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(driverLoginDiagnosticsService).recordPhoneLoginAttempt();
        verify(driverLoginDiagnosticsService).recordPhoneLoginFailure();
    }

    @Test
    void legacyWxLoginIsHiddenWhenCompatibilitySwitchIsDisabled() throws Exception {
        when(shuttleSecurityProperties.isLegacyDriverLoginEnabled()).thenReturn(false);

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"wx-code\",\"vehicleId\":\"BUS-01\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void wxLoginReturnsBadRequestWhenRequiredFieldsAreMissing() throws Exception {
        doThrow(new IllegalArgumentException("code、车辆编号不能为空"))
                .when(driverRequestValidator)
                .validateWxLoginRequest(any());

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "",
                                  "vehicleId": "BUS-01"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("code、车辆编号不能为空"));

        verify(wechatAuthService, never()).codeToSession(anyString(), anyString());
        verify(driverAccountService, never()).bindOrLoginByOpenId(anyString(), anyString(), anyString());
    }

    @Test
    void wxLoginReturnsLoginTokenAndDriverInfo() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-1");
        sessionInfo.setMockMode(true);

        DriverAccount account = driverAccount("openid-1", "driver-a", "BUS-01", "R1");
        DriverSession session = driverSession("token-1234567890abcdef1234567890ab", "openid-1", "BUS-01");

        when(wechatAuthService.codeToSession("wx-code", "BUS-01")).thenReturn(sessionInfo);
        when(driverAccountService.bindOrLoginByOpenId("openid-1", "BUS-01", null))
                .thenReturn(account);
        when(driverIdentityService.createOrRefreshSession(account)).thenReturn(session);

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "wx-code",
                                  "vehicleId": "BUS-01"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("登录成功"))
                .andExpect(jsonPath("$.data.loginToken").value("token-1234567890abcdef1234567890ab"))
                .andExpect(jsonPath("$.data.driver.openId").doesNotExist())
                .andExpect(jsonPath("$.data.driver.vehicleId").value("BUS-01"))
                .andExpect(jsonPath("$.data.mockMode").value(true));
    }

    @Test
    void wxLoginReturnsConflictWhenVehicleBindingFails() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-2");

        when(wechatAuthService.codeToSession("wx-code", "BUS-01")).thenReturn(sessionInfo);
        when(driverAccountService.bindOrLoginByOpenId("openid-2", "BUS-01", null))
                .thenThrow(new DriverAccountConflictException("当前车辆已绑定其他微信号，请联系管理员"));

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "wx-code",
                                  "vehicleId": "BUS-01"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("当前车辆已绑定其他微信号，请联系管理员"));
    }

    @Test
    void wxLoginReturnsForbiddenWhenDriverAccountDisabled() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-disabled");

        when(wechatAuthService.codeToSession("wx-code", "BUS-03")).thenReturn(sessionInfo);
        when(driverAccountService.bindOrLoginByOpenId("openid-disabled", "BUS-03", null))
                .thenThrow(new DriverAccountAccessException("司机账号已停用，请联系管理员"));

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "wx-code",
                                  "vehicleId": "BUS-03"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("司机账号已停用，请联系管理员"));
    }

    @Test
    void logoutRevokesServerSession() throws Exception {
        mockMvc.perform(post("/api/driver/logout")
                        .header("X-Driver-Token", "token-logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("已退出登录"));

        verify(driverIdentityService).revokeSession(any());
    }

    @Test
    void startTripReturnsUpdatedVehicleAndBroadcastsSnapshot() throws Exception {
        DriverAccount account = driverAccount("openid-1", "driver-a", "BUS-01", "R1");
        VehicleLocation location = vehicleLocation("BUS-01", "driver-a", "R1", 36.123456, 117.123456, 0.0, "RUNNING");

        when(driverIdentityService.requireDriverAccount(any())).thenReturn(account);
        when(vehicleLocationService.startTrip("BUS-01", "driver-a", "R1")).thenReturn(location);

        mockMvc.perform(post("/api/driver/start")
                        .header("X-Driver-Token", "token-start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("已发车"))
                .andExpect(jsonPath("$.data.vehicleId").value("BUS-01"))
                .andExpect(jsonPath("$.data.status").value("RUNNING"));

        verify(vehicleLocationService).startTrip("BUS-01", "driver-a", "R1");
        verify(userQueryService).invalidateOverview("R1");
        verify(vehicleUpdatePushService).pushVehicleUpdate(location);
    }

    @Test
    void stopTripReturnsUpdatedVehicleAndBroadcastsSnapshot() throws Exception {
        DriverAccount account = driverAccount("openid-1", "driver-a", "BUS-01", "R1");
        VehicleLocation location = vehicleLocation("BUS-01", "driver-a", "R1", 36.123456, 117.123456, 0.0, "STOPPED");

        when(driverIdentityService.requireDriverAccount(any())).thenReturn(account);
        when(vehicleLocationService.stopTrip("BUS-01")).thenReturn(location);

        mockMvc.perform(post("/api/driver/stop")
                        .header("X-Driver-Token", "token-stop")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("已收车"))
                .andExpect(jsonPath("$.data.vehicleId").value("BUS-01"))
                .andExpect(jsonPath("$.data.status").value("STOPPED"));

        verify(vehicleLocationService).stopTrip("BUS-01");
        verify(userQueryService).invalidateOverview("R1");
        verify(vehicleUpdatePushService).pushVehicleUpdate(location);
    }

    @Test
    void uploadLocationReturnsUpdatedVehicleAndBroadcastsSnapshot() throws Exception {
        DriverAccount account = driverAccount("openid-1", "driver-a", "BUS-01", "R1");
        VehicleLocation location = vehicleLocation("BUS-01", "driver-a", "R1", 36.123456, 117.123456, 8.5, "RUNNING");

        when(driverIdentityService.requireDriverAccount(any())).thenReturn(account);
        when(vehicleLocationService.updateLocation("BUS-01", "driver-a", "R1", 36.123456, 117.123456, 8.5))
                .thenReturn(location);

        mockMvc.perform(post("/api/driver/location")
                        .header("X-Driver-Token", "token-upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "latitude": 36.123456,
                                  "longitude": 117.123456,
                                  "speed": 8.5
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("位置已更新"))
                .andExpect(jsonPath("$.data.vehicleId").value("BUS-01"))
                .andExpect(jsonPath("$.data.status").value("RUNNING"));

        verify(vehicleLocationService).updateLocation("BUS-01", "driver-a", "R1", 36.123456, 117.123456, 8.5);
        verify(userQueryService, never()).invalidateOverview(anyString());
        verify(vehicleUpdatePushService).pushVehicleUpdate(location);
    }

    @Test
    void uploadLocationReturnsBadRequestWhenLatitudeIsInvalid() throws Exception {
        doThrow(new IllegalArgumentException("纬度必须在 -90 到 90 之间"))
                .when(driverRequestValidator)
                .validateLocationUploadRequest(any());

        mockMvc.perform(post("/api/driver/location")
                        .header("X-Driver-Token", "token-upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "latitude": 123.0,
                                  "longitude": 117.123456,
                                  "speed": 8.5
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("纬度必须在 -90 到 90 之间"));

        verify(driverIdentityService, never()).requireDriverAccount(any());
        verify(vehicleLocationService, never()).updateLocation(anyString(), anyString(), anyString(), any(), any(), any());
        verify(userQueryService, never()).invalidateOverview(anyString());
        verify(vehicleUpdatePushService, never()).pushVehicleUpdate(any());
    }

    @Test
    void uploadLocationReturnsBadRequestWhenSpeedIsNegative() throws Exception {
        doThrow(new IllegalArgumentException("速度不能为负数"))
                .when(driverRequestValidator)
                .validateLocationUploadRequest(any());

        mockMvc.perform(post("/api/driver/location")
                        .header("X-Driver-Token", "token-upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "latitude": 36.123456,
                                  "longitude": 117.123456,
                                  "speed": -1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("速度不能为负数"));

        verify(driverIdentityService, never()).requireDriverAccount(any());
        verify(vehicleLocationService, never()).updateLocation(anyString(), anyString(), anyString(), any(), any(), any());
        verify(userQueryService, never()).invalidateOverview(anyString());
        verify(vehicleUpdatePushService, never()).pushVehicleUpdate(any());
    }

    @Test
    void uploadLocationReturnsUnauthorizedWhenDriverTokenIsMissingOrInvalid() throws Exception {
        when(driverIdentityService.requireDriverAccount(any()))
                .thenThrow(new IllegalStateException("Login token is invalid or expired"));

        mockMvc.perform(post("/api/driver/location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "latitude": 36.123456,
                                  "longitude": 117.123456,
                                  "speed": 8.5
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Login token is invalid or expired"));

        verify(vehicleLocationService, never()).updateLocation(anyString(), anyString(), anyString(), any(), any(), any());
        verify(userQueryService, never()).invalidateOverview(anyString());
        verify(vehicleUpdatePushService, never()).pushVehicleUpdate(any());
    }

    @Test
    void uploadLocationReturnsConflictWhenTripHasNotStarted() throws Exception {
        DriverAccount account = driverAccount("openid-2", "driver-b", "BUS-02", "R2");

        when(driverIdentityService.requireDriverAccount(any())).thenReturn(account);
        when(vehicleLocationService.updateLocation("BUS-02", "driver-b", "R2", 36.223456, 117.223456, 0.0))
                .thenThrow(new TripStateException("Trip has not started"));

        mockMvc.perform(post("/api/driver/location")
                        .header("X-Driver-Token", "token-conflict")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "latitude": 36.223456,
                                  "longitude": 117.223456,
                                  "speed": 0.0
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Trip has not started"));

        verify(userQueryService, never()).invalidateOverview(anyString());
        verify(vehicleUpdatePushService, never()).pushVehicleUpdate(any());
    }

    private DriverAccount driverAccount(String openId, String driverName, String vehicleId, String routeId) {
        DriverAccount account = new DriverAccount();
        account.setOpenId(openId);
        account.setDriverName(driverName);
        account.setVehicleId(vehicleId);
        account.setRouteId(routeId);
        account.setEnabled(true);
        return account;
    }

    private DriverSession driverSession(String loginToken, String openId, String vehicleId) {
        DriverSession session = new DriverSession();
        session.setLoginToken(loginToken);
        session.setOpenId(openId);
        session.setVehicleId(vehicleId);
        return session;
    }

    private VehicleLocation vehicleLocation(String vehicleId, String driverName, String routeId,
                                            double latitude, double longitude, double speed, String status) {
        VehicleLocation location = new VehicleLocation();
        location.setVehicleId(vehicleId);
        location.setDriverName(driverName);
        location.setRouteId(routeId);
        location.setLatitude(latitude);
        location.setLongitude(longitude);
        location.setSpeed(speed);
        location.setStatus(status);
        return location;
    }
}
