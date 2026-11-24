package com.example.shuttle.service;

import com.example.shuttle.exception.DriverAccountAccessException;
import com.example.shuttle.exception.DriverAccountConflictException;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.repository.DriverAccountRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class DriverAccountService {
    private static final String VEHICLE_NOT_REGISTERED_MESSAGE = "车辆未预置，请联系管理员";
    private static final String VEHICLE_CONFLICT_MESSAGE = "当前车辆已绑定其他微信号，请联系管理员";
    private static final String OPEN_ID_CONFLICT_MESSAGE = "当前微信号已绑定其他车辆，请联系管理员";
    private static final String DRIVER_DISABLED_MESSAGE = "司机账号已停用，请联系管理员";
    private static final String PAIRING_CODE_REQUIRED_MESSAGE = "车辆首次绑定需要配对码";
    private static final String PAIRING_CODE_INVALID_MESSAGE = "车辆配对码错误";
    private static final String PHONE_ACCOUNT_UNAVAILABLE_MESSAGE = "该手机号未登记为司机账号，请联系管理员";

    private final DriverAccountRepository driverAccountRepository;
    private final RouteService routeService;

    public DriverAccountService(DriverAccountRepository driverAccountRepository, RouteService routeService) {
        this.driverAccountRepository = driverAccountRepository;
        this.routeService = routeService;
    }

    @Transactional
    public DriverAccount bindOrLoginByOpenId(String openId, String vehicleId, String pairingCode) {
        openId = normalizeRequired(openId, "openid 不能为空");
        vehicleId = normalizeRequired(vehicleId, "车辆编号不能为空");
        DriverAccount existingByVehicleId = requireVehicleAccount(vehicleId);
        ensureAccountEnabled(existingByVehicleId);

        DriverAccount existingByOpenId = findByOpenId(openId);
        if (existingByOpenId != null && !vehicleId.equals(existingByOpenId.getVehicleId())) {
            throw new DriverAccountConflictException(OPEN_ID_CONFLICT_MESSAGE);
        }

        String boundOpenId = normalizeOpenId(existingByVehicleId.getOpenId());
        if (boundOpenId == null) {
            verifyPairingCode(existingByVehicleId, pairingCode);
            int updated;
            try {
                updated = driverAccountRepository.bindOpenIdIfAbsent(openId, vehicleId);
            } catch (DuplicateKeyException ex) {
                throw new DriverAccountConflictException(OPEN_ID_CONFLICT_MESSAGE, ex);
            }
            existingByVehicleId = requireVehicleAccount(vehicleId);
            boundOpenId = normalizeOpenId(existingByVehicleId.getOpenId());
            if (updated == 0 && boundOpenId == null) {
                throw new DriverAccountConflictException(VEHICLE_CONFLICT_MESSAGE);
            }
        }

        if (boundOpenId != null && !openId.equals(boundOpenId)) {
            throw new DriverAccountConflictException(VEHICLE_CONFLICT_MESSAGE);
        }

        ensureAccountEnabled(existingByVehicleId);
        return existingByVehicleId;
    }

    @Transactional
    public DriverAccount bindOrLoginByPhone(String openId, String phoneLookupHash) {
        openId = normalizeRequired(openId, "openid 不能为空");
        phoneLookupHash = normalizeRequired(phoneLookupHash, "手机号身份摘要不能为空");

        DriverAccount account = driverAccountRepository.findByPhoneLookupHash(phoneLookupHash);
        if (account == null || Boolean.FALSE.equals(account.getEnabled())) {
            throw new DriverAccountAccessException(PHONE_ACCOUNT_UNAVAILABLE_MESSAGE);
        }
        routeService.requireRoute(account.getRouteId());

        DriverAccount existingByOpenId = findByOpenId(openId);
        if (existingByOpenId != null && !account.getVehicleId().equals(existingByOpenId.getVehicleId())) {
            throw new DriverAccountAccessException(PHONE_ACCOUNT_UNAVAILABLE_MESSAGE);
        }

        String boundOpenId = normalizeOpenId(account.getOpenId());
        if (boundOpenId == null) {
            try {
                driverAccountRepository.bindOpenIdByPhoneIfAbsent(openId, phoneLookupHash);
            } catch (DuplicateKeyException ex) {
                throw new DriverAccountAccessException(PHONE_ACCOUNT_UNAVAILABLE_MESSAGE);
            }
            account = driverAccountRepository.findByPhoneLookupHash(phoneLookupHash);
            if (account == null) {
                throw new DriverAccountAccessException(PHONE_ACCOUNT_UNAVAILABLE_MESSAGE);
            }
            boundOpenId = normalizeOpenId(account.getOpenId());
        }

        if (!openId.equals(boundOpenId)) {
            throw new DriverAccountAccessException(PHONE_ACCOUNT_UNAVAILABLE_MESSAGE);
        }
        if (Boolean.FALSE.equals(account.getEnabled())) {
            throw new DriverAccountAccessException(PHONE_ACCOUNT_UNAVAILABLE_MESSAGE);
        }
        return account;
    }

    public DriverAccount findByOpenId(String openId) {
        return driverAccountRepository.findByOpenId(openId);
    }

    public DriverAccount findByVehicleId(String vehicleId) {
        return driverAccountRepository.findByVehicleId(vehicleId);
    }

    private DriverAccount requireVehicleAccount(String vehicleId) {
        DriverAccount account = findByVehicleId(vehicleId);
        if (account == null) {
            throw new IllegalArgumentException(VEHICLE_NOT_REGISTERED_MESSAGE);
        }
        routeService.requireRoute(account.getRouteId());
        return account;
    }

    private void ensureAccountEnabled(DriverAccount account) {
        if (account != null && Boolean.FALSE.equals(account.getEnabled())) {
            throw new DriverAccountAccessException(DRIVER_DISABLED_MESSAGE);
        }
    }

    private String normalizeOpenId(String openId) {
        if (openId == null || openId.isBlank()) {
            return null;
        }
        return openId;
    }

    private void verifyPairingCode(DriverAccount account, String pairingCode) {
        if (pairingCode == null || pairingCode.isBlank()) {
            throw new DriverAccountAccessException(PAIRING_CODE_REQUIRED_MESSAGE);
        }
        String expectedHash = account.getPairingCodeHash();
        if (expectedHash == null || expectedHash.isBlank()) {
            throw new DriverAccountAccessException(PAIRING_CODE_REQUIRED_MESSAGE);
        }
        byte[] expected = expectedHash.toLowerCase().getBytes(StandardCharsets.UTF_8);
        byte[] actual = sha256(pairingCode.trim()).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new DriverAccountAccessException(PAIRING_CODE_INVALID_MESSAGE);
        }
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }

    private String normalizeRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
