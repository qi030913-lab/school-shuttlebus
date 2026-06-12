package com.example.shuttle.service;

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
    void bindOrRegisterByOpenIdThrowsWhenVehicleBelongsToAnotherOpenId() {
        String openId = "openid-new";
        String vehicleId = "BUS-01";

        when(routeService.requireRoute("R2")).thenReturn(route("R2"));
        when(driverAccountRepository.findByOpenId(openId)).thenReturn(null);
        when(driverAccountRepository.findByVehicleId(vehicleId))
                .thenReturn(account("openid-old", "Old Driver", vehicleId, "R1"));

        assertThrows(DriverAccountConflictException.class,
                () -> service.bindOrRegisterByOpenId(openId, "New Driver", vehicleId, "R2"));
    }

    @Test
    void bindOrRegisterByOpenIdInsertsNewAccountWhenBindingDoesNotExist() {
        String openId = "openid-1";
        String driverName = "Alice";
        String vehicleId = "BUS-01";
        String routeId = "R1";
        DriverAccount insertedAccount = account(openId, driverName, vehicleId, routeId);

        when(routeService.requireRoute(routeId)).thenReturn(route(routeId));
        when(driverAccountRepository.findByOpenId(openId)).thenReturn(null, insertedAccount);
        when(driverAccountRepository.findByVehicleId(vehicleId)).thenReturn(null);

        DriverAccount result = service.bindOrRegisterByOpenId(openId, driverName, vehicleId, routeId);

        assertEquals(openId, result.getOpenId());
        assertEquals(vehicleId, result.getVehicleId());
        verify(driverAccountRepository).insertAccount(openId, driverName, vehicleId, routeId);
    }

    @Test
    void bindOrRegisterByOpenIdUpdatesExistingAccountForSameOpenId() {
        String openId = "openid-1";
        String driverName = "Alice Updated";
        String vehicleId = "BUS-02";
        String routeId = "R2";
        DriverAccount existingAccount = account(openId, "Alice", "BUS-01", "R1");
        DriverAccount updatedAccount = account(openId, driverName, vehicleId, routeId);

        when(routeService.requireRoute(routeId)).thenReturn(route(routeId));
        when(driverAccountRepository.findByOpenId(openId)).thenReturn(existingAccount, updatedAccount);
        when(driverAccountRepository.findByVehicleId(vehicleId)).thenReturn(null);

        DriverAccount result = service.bindOrRegisterByOpenId(openId, driverName, vehicleId, routeId);

        assertEquals(driverName, result.getDriverName());
        assertEquals(vehicleId, result.getVehicleId());
        assertEquals(routeId, result.getRouteId());
        verify(driverAccountRepository).updateAccountByOpenId(openId, driverName, vehicleId, routeId);
    }

    @Test
    void bindOrRegisterByOpenIdThrowsConflictWhenInsertHitsDuplicateKey() {
        String openId = "openid-dup";
        String driverName = "Alice";
        String vehicleId = "BUS-09";
        String routeId = "R9";

        when(routeService.requireRoute(routeId)).thenReturn(route(routeId));
        when(driverAccountRepository.findByOpenId(openId)).thenReturn(null);
        when(driverAccountRepository.findByVehicleId(vehicleId)).thenReturn(null);
        doThrow(new DuplicateKeyException("duplicate"))
                .when(driverAccountRepository)
                .insertAccount(openId, driverName, vehicleId, routeId);

        DriverAccountConflictException ex = assertThrows(DriverAccountConflictException.class,
                () -> service.bindOrRegisterByOpenId(openId, driverName, vehicleId, routeId));

        assertEquals("Vehicle is already bound to another driver account", ex.getMessage());
    }

    @Test
    void bindOrRegisterByOpenIdThrowsWhenRouteDoesNotExist() {
        when(routeService.requireRoute("R404")).thenThrow(new IllegalArgumentException("线路不存在: R404"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.bindOrRegisterByOpenId("openid-404", "Alice", "BUS-01", "R404"));

        assertEquals("线路不存在: R404", ex.getMessage());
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
