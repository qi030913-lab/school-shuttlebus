package com.example.shuttle.service;

import com.example.shuttle.config.WechatMiniAppProperties;
import com.example.shuttle.model.DriverSession;
import com.example.shuttle.repository.DriverSessionRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class DriverSessionService {
    private static final String SESSION_CREATE_FAILED_MESSAGE = "Failed to create driver session";
    private static final String SESSION_INVALID_MESSAGE = "\u767b\u5f55\u6001\u65e0\u6548\u6216\u5df2\u8fc7\u671f\uff0c\u8bf7\u91cd\u65b0\u767b\u5f55";

    private final DriverSessionRepository driverSessionRepository;
    private final WechatMiniAppProperties properties;

    public DriverSessionService(DriverSessionRepository driverSessionRepository, WechatMiniAppProperties properties) {
        this.driverSessionRepository = driverSessionRepository;
        this.properties = properties;
    }

    @Transactional
    public DriverSession createOrRefresh(String openId, String vehicleId) {
        String token = generateLoginToken();
        LocalDateTime expireAt = LocalDateTime.now().plusDays(properties.getSessionExpireDays());

        int updated = driverSessionRepository.updateSessionByOpenId(token, openId, vehicleId, expireAt);
        if (updated == 0) {
            try {
                driverSessionRepository.insertSession(token, openId, vehicleId, expireAt);
            } catch (DuplicateKeyException ex) {
                driverSessionRepository.updateSessionByOpenId(token, openId, vehicleId, expireAt);
            }
        }

        DriverSession session = driverSessionRepository.findByOpenId(openId);
        if (session == null) {
            session = new DriverSession();
        }
        session.setLoginToken(token);
        session.setOpenId(openId);
        session.setVehicleId(vehicleId);
        session.setExpireAt(expireAt);
        return session;
    }

    public DriverSession findValidByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        DriverSession session = driverSessionRepository.findValidByToken(token);
        if (session != null) {
            session.setLoginToken(token);
        }
        return session;
    }

    public DriverSession requireValidToken(String token) {
        DriverSession session = findValidByToken(token);
        if (session == null) {
            throw new IllegalStateException(SESSION_INVALID_MESSAGE);
        }
        return session;
    }

    public void revokeToken(String token) {
        if (token != null && !token.isBlank()) {
            driverSessionRepository.deleteByToken(token);
        }
    }

    private String generateLoginToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }

}
