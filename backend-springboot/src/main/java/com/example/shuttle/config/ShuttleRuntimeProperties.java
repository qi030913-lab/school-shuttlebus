package com.example.shuttle.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "shuttle.runtime")
public class ShuttleRuntimeProperties {
    private long vehicleOfflineSeconds = 60;

    public long getVehicleOfflineSeconds() {
        return vehicleOfflineSeconds;
    }

    public void setVehicleOfflineSeconds(long vehicleOfflineSeconds) {
        this.vehicleOfflineSeconds = vehicleOfflineSeconds;
    }
}
