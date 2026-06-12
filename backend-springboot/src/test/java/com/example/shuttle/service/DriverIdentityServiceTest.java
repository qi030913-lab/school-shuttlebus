package com.example.shuttle.service;

import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.DriverSession;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverIdentityServiceTest {
    @Mock
    private DriverSessionService driverSessionService;

    @Mock
    private DriverAccountService driverAccountService;

    @Mock
    private HttpServletRequest request;

    private DriverIdentityService driverIdentityService;

    @BeforeEach
    void setUp() {
        driverIdentityService = new DriverIdentityService(driverSessionService, driverAccountService);
    }

    @Test
    void createOrRefreshSessionDelegatesToSessionService() {
        DriverAccount account = driverAccount("openid-1", "driver-a", "BUS-01", "R1");
        DriverSession session = driverSession("token-1", "openid-1", "BUS-01");
        when(driverSessionService.createOrRefresh("openid-1", "BUS-01")).thenReturn(session);

        DriverSession result = driverIdentityService.createOrRefreshSession(account);

        assertSame(session, result);
    }

    @Test
    void requireDriverAccountReturnsBoundAccount() {
        DriverSession session = driverSession("token-2", "openid-2", "BUS-02");
        DriverAccount account = driverAccount("openid-2", "driver-b", "BUS-02", "R2");
        when(request.getHeader("X-Driver-Token")).thenReturn("token-2");
        when(driverSessionService.requireValidToken("token-2")).thenReturn(session);
        when(driverAccountService.findByOpenId("openid-2")).thenReturn(account);

        DriverAccount result = driverIdentityService.requireDriverAccount(request);

        assertSame(account, result);
    }

    @Test
    void requireDriverAccountThrowsWhenAccountDoesNotExist() {
        DriverSession session = driverSession("token-3", "openid-3", "BUS-03");
        when(request.getHeader("X-Driver-Token")).thenReturn("token-3");
        when(driverSessionService.requireValidToken("token-3")).thenReturn(session);
        when(driverAccountService.findByOpenId("openid-3")).thenReturn(null);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> driverIdentityService.requireDriverAccount(request));

        assertEquals("司机账号不存在，请重新登录", ex.getMessage());
    }

    private DriverAccount driverAccount(String openId, String driverName, String vehicleId, String routeId) {
        DriverAccount account = new DriverAccount();
        account.setOpenId(openId);
        account.setDriverName(driverName);
        account.setVehicleId(vehicleId);
        account.setRouteId(routeId);
        return account;
    }

    private DriverSession driverSession(String loginToken, String openId, String vehicleId) {
        DriverSession session = new DriverSession();
        session.setLoginToken(loginToken);
        session.setOpenId(openId);
        session.setVehicleId(vehicleId);
        return session;
    }
}
