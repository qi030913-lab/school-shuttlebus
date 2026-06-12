package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.model.DriverSession;
import com.example.shuttle.repository.DriverSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverSessionServiceTest {

    @Mock
    private DriverSessionRepository driverSessionRepository;

    private DriverSessionService service;

    @BeforeEach
    void setUp() {
        WechatMiniAppProperties properties = new WechatMiniAppProperties();
        properties.setSessionExpireDays(7);
        service = new DriverSessionService(driverSessionRepository, properties);
    }

    @Test
    void createOrRefreshUpdatesExistingSessionWithNewToken() {
        String openId = "openid-1";
        String vehicleId = "BUS-01";
        AtomicReference<String> issuedToken = new AtomicReference<>();

        when(driverSessionRepository.updateSessionByOpenId(any(), eq(openId), eq(vehicleId), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    issuedToken.set(invocation.getArgument(0, String.class));
                    return 1;
                });
        when(driverSessionRepository.findByOpenId(openId)).thenAnswer(invocation ->
                session(issuedToken.get(), openId, vehicleId)
        );

        DriverSession result = service.createOrRefresh(openId, vehicleId);

        assertFreshToken(result.getLoginToken());
        assertEquals(issuedToken.get(), result.getLoginToken());
    }

    @Test
    void createOrRefreshInsertsSessionWhenNoneExists() {
        String openId = "openid-2";
        String vehicleId = "BUS-02";
        AtomicReference<String> issuedToken = new AtomicReference<>();

        when(driverSessionRepository.updateSessionByOpenId(any(), eq(openId), eq(vehicleId), any(LocalDateTime.class)))
                .thenReturn(0);
        when(driverSessionRepository.findByOpenId(openId)).thenAnswer(invocation ->
                session(issuedToken.get(), openId, vehicleId)
        );
        org.mockito.Mockito.doAnswer(invocation -> {
            issuedToken.set(invocation.getArgument(0, String.class));
            return null;
        }).when(driverSessionRepository).insertSession(any(), eq(openId), eq(vehicleId), any(LocalDateTime.class));

        DriverSession result = service.createOrRefresh(openId, vehicleId);

        assertFreshToken(result.getLoginToken());
        assertEquals(issuedToken.get(), result.getLoginToken());
        verify(driverSessionRepository).insertSession(any(), eq(openId), eq(vehicleId), any(LocalDateTime.class));
    }

    @Test
    void createOrRefreshRetriesUpdateWhenConcurrentInsertOccurs() {
        String openId = "openid-3";
        String vehicleId = "BUS-03";
        AtomicReference<String> latestToken = new AtomicReference<>();
        AtomicInteger updateCalls = new AtomicInteger();

        when(driverSessionRepository.updateSessionByOpenId(any(), eq(openId), eq(vehicleId), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    latestToken.set(invocation.getArgument(0, String.class));
                    return updateCalls.getAndIncrement() == 0 ? 0 : 1;
                });
        doThrow(new DuplicateKeyException("duplicate"))
                .when(driverSessionRepository)
                .insertSession(any(), eq(openId), eq(vehicleId), any(LocalDateTime.class));
        when(driverSessionRepository.findByOpenId(openId)).thenAnswer(invocation ->
                session(latestToken.get(), openId, vehicleId)
        );

        DriverSession result = service.createOrRefresh(openId, vehicleId);

        assertFreshToken(result.getLoginToken());
        assertEquals(2, updateCalls.get());
        assertEquals(latestToken.get(), result.getLoginToken());
    }

    @Test
    void requireValidTokenThrowsWhenSessionMissing() {
        when(driverSessionRepository.findValidByToken("token-missing")).thenReturn(null);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.requireValidToken("token-missing"));

        assertEquals("登录态无效或已过期，请重新登录", ex.getMessage());
    }

    private DriverSession session(String token, String openId, String vehicleId) {
        DriverSession session = new DriverSession();
        session.setLoginToken(token);
        session.setOpenId(openId);
        session.setVehicleId(vehicleId);
        session.setExpireAt(LocalDateTime.now().plusDays(7));
        return session;
    }

    private void assertFreshToken(String token) {
        assertNotNull(token);
        assertEquals(32, token.length());
        assertTrue(token.matches("[0-9a-f]+"));
    }
}
