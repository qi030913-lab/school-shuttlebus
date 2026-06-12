package com.example.shuttle.controller;

import com.example.shuttle.exception.DriverAccountConflictException;
import com.example.shuttle.exception.TripStateException;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.DriverSession;
import com.example.shuttle.model.VehicleLocation;
import com.example.shuttle.model.WxCode2SessionResult;
import com.example.shuttle.service.DriverAccountService;
import com.example.shuttle.service.DriverIdentityService;
import com.example.shuttle.service.DriverRequestValidator;
import com.example.shuttle.service.VehicleLocationService;
import com.example.shuttle.service.VehicleUpdatePushService;
import com.example.shuttle.service.WechatAuthService;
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
    private WechatAuthService wechatAuthService;

    @Test
    void wxLoginReturnsBadRequestWhenRequiredFieldsAreMissing() throws Exception {
        doThrow(new IllegalArgumentException("code、司机姓名、车辆编号、线路不能为空"))
                .when(driverRequestValidator)
                .validateWxLoginRequest(any());

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "",
                                  "driverName": "driver-a",
                                  "vehicleId": "BUS-01",
                                  "routeId": "R1"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("code、司机姓名、车辆编号、线路不能为空"));

        verify(wechatAuthService, never()).codeToSession(anyString());
        verify(driverAccountService, never()).bindOrRegisterByOpenId(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void wxLoginReturnsLoginTokenAndDriverInfo() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-1");
        sessionInfo.setMockMode(true);

        DriverAccount account = driverAccount("openid-1", "driver-a", "BUS-01", "R1");
        DriverSession session = driverSession("token-1234567890abcdef1234567890ab", "openid-1", "BUS-01");

        when(wechatAuthService.codeToSession("wx-code")).thenReturn(sessionInfo);
        when(driverAccountService.bindOrRegisterByOpenId("openid-1", "driver-a", "BUS-01", "R1"))
                .thenReturn(account);
        when(driverIdentityService.createOrRefreshSession(account)).thenReturn(session);

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "wx-code",
                                  "driverName": "driver-a",
                                  "vehicleId": "BUS-01",
                                  "routeId": "R1"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("登录成功"))
                .andExpect(jsonPath("$.data.loginToken").value("token-1234567890abcdef1234567890ab"))
                .andExpect(jsonPath("$.data.driver.openId").value("openid-1"))
                .andExpect(jsonPath("$.data.driver.vehicleId").value("BUS-01"))
                .andExpect(jsonPath("$.data.mockMode").value(true));
    }

    @Test
    void wxLoginReturnsConflictWhenVehicleBindingFails() throws Exception {
        WxCode2SessionResult sessionInfo = new WxCode2SessionResult();
        sessionInfo.setOpenId("openid-2");

        when(wechatAuthService.codeToSession("wx-code")).thenReturn(sessionInfo);
        when(driverAccountService.bindOrRegisterByOpenId("openid-2", "driver-b", "BUS-01", "R1"))
                .thenThrow(new DriverAccountConflictException("Vehicle is already bound to another driver account"));

        mockMvc.perform(post("/api/driver/wx-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "wx-code",
                                  "driverName": "driver-b",
                                  "vehicleId": "BUS-01",
                                  "routeId": "R1"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Vehicle is already bound to another driver account"));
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
