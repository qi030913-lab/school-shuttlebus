package com.example.shuttle.service;

import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.DriverSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

@Service
public class DriverIdentityService {
    private static final String DRIVER_TOKEN_HEADER = "X-Driver-Token";
    private static final String DRIVER_ACCOUNT_MISSING_MESSAGE =
            "\u53f8\u673a\u8d26\u53f7\u4e0d\u5b58\u5728\uff0c\u8bf7\u91cd\u65b0\u767b\u5f55";

    private final DriverSessionService driverSessionService;
    private final DriverAccountService driverAccountService;

    public DriverIdentityService(DriverSessionService driverSessionService,
                                 DriverAccountService driverAccountService) {
        this.driverSessionService = driverSessionService;
        this.driverAccountService = driverAccountService;
    }

    public DriverSession createOrRefreshSession(DriverAccount account) {
        return driverSessionService.createOrRefresh(account.getOpenId(), account.getVehicleId());
    }

    public DriverSession requireSession(HttpServletRequest request) {
        String token = request.getHeader(DRIVER_TOKEN_HEADER);
        return driverSessionService.requireValidToken(token);
    }

    public DriverAccount requireDriverAccount(HttpServletRequest request) {
        DriverSession session = requireSession(request);
        DriverAccount account = driverAccountService.findByOpenId(session.getOpenId());
        if (account == null) {
            throw new IllegalStateException(DRIVER_ACCOUNT_MISSING_MESSAGE);
        }
        return account;
    }
}
