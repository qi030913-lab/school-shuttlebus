package com.example.shuttle.service;

import com.example.shuttle.exception.DriverAccountConflictException;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.repository.DriverAccountRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DriverAccountService {
    private static final String VEHICLE_CONFLICT_MESSAGE = "Vehicle is already bound to another driver account";

    private final DriverAccountRepository driverAccountRepository;
    private final RouteService routeService;

    public DriverAccountService(DriverAccountRepository driverAccountRepository, RouteService routeService) {
        this.driverAccountRepository = driverAccountRepository;
        this.routeService = routeService;
    }

    @Transactional
    public DriverAccount bindOrRegisterByOpenId(String openId, String driverName, String vehicleId, String routeId) {
        routeService.requireRoute(routeId);
        DriverAccount existingByOpenId = findByOpenId(openId);
        DriverAccount existingByVehicleId = findByVehicleId(vehicleId);

        if (existingByVehicleId != null && !openId.equals(existingByVehicleId.getOpenId())) {
            throw new DriverAccountConflictException(VEHICLE_CONFLICT_MESSAGE);
        }

        try {
            if (existingByOpenId == null) {
                driverAccountRepository.insertAccount(openId, driverName, vehicleId, routeId);
            } else {
                driverAccountRepository.updateAccountByOpenId(openId, driverName, vehicleId, routeId);
            }
        } catch (DuplicateKeyException ex) {
            throw new DriverAccountConflictException(VEHICLE_CONFLICT_MESSAGE, ex);
        }

        return findByOpenId(openId);
    }

    public DriverAccount findByOpenId(String openId) {
        return driverAccountRepository.findByOpenId(openId);
    }

    public DriverAccount findByVehicleId(String vehicleId) {
        return driverAccountRepository.findByVehicleId(vehicleId);
    }
}
