package com.example.shuttle.service;

import com.example.shuttle.exception.DriverAccountAccessException;
import com.example.shuttle.exception.DriverAccountConflictException;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.RouteInfo;
import com.example.shuttle.repository.DriverAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverAccountServiceTest {

    @Mock
    private DriverAccountRepository driverAccountRepository;

    @Mock
    private RouteService routeService;

    private DriverAccountService service;

    @BeforeEach
    void setUp() {
        service = new DriverAccountService(driverAccountRepository, routeService);
    }

    @Test
    void bindOrLoginByOpenIdThrowsWhenVehicleBelongsToAnotherOpenId() {
        String openId = "openid-new";
        String vehicleId = "BUS-01";
        DriverAccount boundAccount = account("openid-old", "Old Driver", vehicleId, "R1");

        when(driverAccountRepository.findByVehicleId(vehicleId)).thenReturn(boundAccount);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        assertThrows(DriverAccountConflictException.class,
                () -> service.bindOrLoginByOpenId(openId, vehicleId, null));
    }

    @Test
    void bindOrLoginByOpenIdBindsOpenIdWhenVehicleIsPreRegistered() {
        String openId = "openid-1";
        String vehicleId = "BUS-01";
        DriverAccount preRegisteredAccount = account(null, "Alice", vehicleId, "R1");
        preRegisteredAccount.setPairingCodeHash("9157a26d78ddfa4e01d61409b97143280af9ac5026987ae901b971c1384dd188");
        DriverAccount boundAccount = account(openId, "Alice", vehicleId, "R1");

        when(driverAccountRepository.findByVehicleId(vehicleId)).thenReturn(preRegisteredAccount, boundAccount);
        when(driverAccountRepository.findByOpenId(openId)).thenReturn(null);
        when(driverAccountRepository.bindOpenIdIfAbsent(openId, vehicleId)).thenReturn(1);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        DriverAccount result = service.bindOrLoginByOpenId(openId, vehicleId, "BUS01-PAIR-2026");

        assertEquals(openId, result.getOpenId());
        assertEquals(vehicleId, result.getVehicleId());
        verify(driverAccountRepository).bindOpenIdIfAbsent(openId, vehicleId);
    }

    @Test
    void bindOrLoginByOpenIdReturnsExistingBindingForSameOpenId() {
        String openId = "openid-1";
        String vehicleId = "BUS-02";
        DriverAccount existingAccount = account(openId, "Alice", vehicleId, "R2");

        when(driverAccountRepository.findByOpenId(openId)).thenReturn(existingAccount);
        when(driverAccountRepository.findByVehicleId(vehicleId)).thenReturn(existingAccount);
        when(routeService.requireRoute("R2")).thenReturn(route("R2"));

        DriverAccount result = service.bindOrLoginByOpenId(openId, vehicleId, null);

        assertSame(existingAccount, result);
    }

    @Test
    void bindOrLoginByOpenIdThrowsWhenOpenIdAlreadyBoundToAnotherVehicle() {
        String openId = "openid-dup";
        DriverAccount openIdAccount = account(openId, "Alice", "BUS-09", "R9");
        DriverAccount targetVehicleAccount = account(null, "Bob", "BUS-10", "R1");

        when(driverAccountRepository.findByOpenId(openId)).thenReturn(openIdAccount);
        when(driverAccountRepository.findByVehicleId("BUS-10")).thenReturn(targetVehicleAccount);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        DriverAccountConflictException ex = assertThrows(DriverAccountConflictException.class,
                () -> service.bindOrLoginByOpenId(openId, "BUS-10", null));

        assertEquals("当前微信号已绑定其他车辆，请联系管理员", ex.getMessage());
    }

    @Test
    void bindOrLoginByOpenIdThrowsWhenVehicleIsNotPreRegistered() {
        when(driverAccountRepository.findByVehicleId("BUS-404")).thenReturn(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.bindOrLoginByOpenId("openid-404", "BUS-404", null));

        assertEquals("车辆未预置，请联系管理员", ex.getMessage());
    }

    @Test
    void bindOrLoginByOpenIdThrowsWhenDriverAccountDisabled() {
        DriverAccount disabledAccount = account(null, "Alice", "BUS-66", "R1");
        disabledAccount.setEnabled(false);
        when(driverAccountRepository.findByVehicleId("BUS-66")).thenReturn(disabledAccount);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        DriverAccountAccessException ex = assertThrows(DriverAccountAccessException.class,
                () -> service.bindOrLoginByOpenId("openid-disabled", "BUS-66", null));

        assertEquals("司机账号已停用，请联系管理员", ex.getMessage());
    }

    @Test
    void bindOrLoginByOpenIdRequiresAndVerifiesPairingCodeForFirstBinding() {
        DriverAccount account = account(null, "Alice", "BUS-PAIR", "R1");
        account.setPairingCodeHash("9157a26d78ddfa4e01d61409b97143280af9ac5026987ae901b971c1384dd188");
        DriverAccount bound = account("openid-pair", "Alice", "BUS-PAIR", "R1");

        when(driverAccountRepository.findByVehicleId("BUS-PAIR")).thenReturn(account, bound);
        when(driverAccountRepository.findByOpenId("openid-pair")).thenReturn(null);
        when(driverAccountRepository.bindOpenIdIfAbsent("openid-pair", "BUS-PAIR")).thenReturn(1);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        DriverAccount result = service.bindOrLoginByOpenId("openid-pair", "BUS-PAIR", "BUS01-PAIR-2026");

        assertEquals("openid-pair", result.getOpenId());
        verify(driverAccountRepository).bindOpenIdIfAbsent("openid-pair", "BUS-PAIR");
    }

    @Test
    void bindOrLoginByOpenIdRejectsWrongPairingCode() {
        DriverAccount account = account(null, "Alice", "BUS-PAIR", "R1");
        account.setPairingCodeHash("9157a26d78ddfa4e01d61409b97143280af9ac5026987ae901b971c1384dd188");
        when(driverAccountRepository.findByVehicleId("BUS-PAIR")).thenReturn(account);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        assertThrows(DriverAccountAccessException.class,
                () -> service.bindOrLoginByOpenId("openid-pair", "BUS-PAIR", "wrong-code"));
    }

    @Test
    void bindOrLoginByOpenIdTranslatesConcurrentOpenIdBindingConflict() {
        DriverAccount account = account(null, "Alice", "BUS-PAIR", "R1");
        account.setPairingCodeHash("9157a26d78ddfa4e01d61409b97143280af9ac5026987ae901b971c1384dd188");
        when(driverAccountRepository.findByVehicleId("BUS-PAIR")).thenReturn(account);
        when(driverAccountRepository.findByOpenId("openid-race")).thenReturn(null);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));
        doThrow(new DuplicateKeyException("duplicate open_id"))
                .when(driverAccountRepository)
                .bindOpenIdIfAbsent("openid-race", "BUS-PAIR");

        DriverAccountConflictException ex = assertThrows(DriverAccountConflictException.class,
                () -> service.bindOrLoginByOpenId("openid-race", "BUS-PAIR", "BUS01-PAIR-2026"));

        assertEquals("当前微信号已绑定其他车辆，请联系管理员", ex.getMessage());
    }

    @Test
    void bindOrLoginByPhoneBindsWechatIdentityToRegisteredPhoneAccount() {
        DriverAccount unbound = account(null, "Alice", "BUS-01", "R1");
        unbound.setPhoneLookupHash("phone-hash");
        DriverAccount bound = account("openid-phone", "Alice", "BUS-01", "R1");
        bound.setPhoneLookupHash("phone-hash");

        when(driverAccountRepository.findByPhoneLookupHash("phone-hash")).thenReturn(unbound, bound);
        when(driverAccountRepository.findByOpenId("openid-phone")).thenReturn(null);
        when(driverAccountRepository.bindOpenIdByPhoneIfAbsent("openid-phone", "phone-hash")).thenReturn(1);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        DriverAccount result = service.bindOrLoginByPhone("openid-phone", "phone-hash");

        assertSame(bound, result);
        verify(driverAccountRepository).bindOpenIdByPhoneIfAbsent("openid-phone", "phone-hash");
    }

    @Test
    void bindOrLoginByPhoneUsesSameMessageForUnknownAndDisabledAccounts() {
        when(driverAccountRepository.findByPhoneLookupHash("unknown-hash")).thenReturn(null);
        DriverAccount disabled = account(null, "Alice", "BUS-02", "R2");
        disabled.setEnabled(false);
        when(driverAccountRepository.findByPhoneLookupHash("disabled-hash")).thenReturn(disabled);

        DriverAccountAccessException unknown = assertThrows(DriverAccountAccessException.class,
                () -> service.bindOrLoginByPhone("openid-a", "unknown-hash"));
        DriverAccountAccessException disabledResult = assertThrows(DriverAccountAccessException.class,
                () -> service.bindOrLoginByPhone("openid-b", "disabled-hash"));

        assertEquals("该手机号未登记为司机账号，请联系管理员", unknown.getMessage());
        assertEquals(unknown.getMessage(), disabledResult.getMessage());
    }

    @Test
    void bindOrLoginByPhoneRejectsWechatIdentityBoundToAnotherVehicle() {
        DriverAccount target = account(null, "Alice", "BUS-01", "R1");
        DriverAccount existing = account("openid-dup", "Bob", "BUS-02", "R2");
        when(driverAccountRepository.findByPhoneLookupHash("phone-hash")).thenReturn(target);
        when(driverAccountRepository.findByOpenId("openid-dup")).thenReturn(existing);
        when(routeService.requireRoute("R1")).thenReturn(route("R1"));

        DriverAccountAccessException ex = assertThrows(DriverAccountAccessException.class,
                () -> service.bindOrLoginByPhone("openid-dup", "phone-hash"));
        assertEquals("该手机号未登记为司机账号，请联系管理员", ex.getMessage());
    }

    private DriverAccount account(String openId, String driverName, String vehicleId, String routeId) {
        DriverAccount account = new DriverAccount();
        account.setOpenId(openId);
        account.setDriverName(driverName);
        account.setVehicleId(vehicleId);
        account.setRouteId(routeId);
        account.setEnabled(true);
        return account;
    }

    private RouteInfo route(String routeId) {
        RouteInfo route = new RouteInfo();
        route.setRouteId(routeId);
        route.setRouteName("route-" + routeId.toLowerCase());
        return route;
    }
}
