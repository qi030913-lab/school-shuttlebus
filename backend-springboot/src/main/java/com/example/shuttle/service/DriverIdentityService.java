package com.example.shuttle.service;

import com.example.shuttle.exception.DriverAccountAccessException;
import com.example.shuttle.model.DriverAccount;
import com.example.shuttle.model.DriverSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

@Service
public class DriverIdentityService {
    private static final String DRIVER_TOKEN_HEADER = "X-Driver-Token";
    private static final String DRIVER_ACCOUNT_MISSING_MESSAGE =
            "\u53f8\u673a\u8d26\u53f7\u4e0d\u5b58\u5728\uff0c\u8bf7\u91cd\u65b0\u767b\u5f55";
    private static final String DRIVER_ACCOUNT_DISABLED_MESSAGE =
            "\u53f8\u673a\u8d26\u53f7\u5df2\u505c\u7528\uff0c\u8bf7\u8054\u7cfb\u7ba1\u7406\u5458";
    private static final String DRIVER_BINDING_CHANGED_MESSAGE =
            "\u53f8\u673a\u8f66\u8f86\u7ed1\u5b9a\u5df2\u53d8\u66f4\uff0c\u8bf7\u91cd\u65b0\u767b\u5f55";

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
        if (Boolean.FALSE.equals(account.getEnabled())) {
            throw new DriverAccountAccessException(DRIVER_ACCOUNT_DISABLED_MESSAGE);
        }
        if (!session.getVehicleId().equals(account.getVehicleId())) {
            throw new IllegalStateException(DRIVER_BINDING_CHANGED_MESSAGE);
        }
        return account;
    }

    public void revokeSession(HttpServletRequest request) {
        driverSessionService.revokeToken(request.getHeader(DRIVER_TOKEN_HEADER));
    }
}
