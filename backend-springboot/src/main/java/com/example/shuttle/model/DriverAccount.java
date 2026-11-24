package com.example.shuttle.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

public class DriverAccount {
    @JsonIgnore
    private String openId;
    private String driverName;
    @JsonIgnore
    private String phone;
    @JsonIgnore
    private String phoneLookupHash;
    private String vehicleId;
    private String routeId;
    private String routeName;
    private Boolean enabled;
    @JsonIgnore
    private String pairingCodeHash;

    public String getOpenId() {
        return openId;
    }

    public void setOpenId(String openId) {
        this.openId = openId;
    }

    public String getDriverName() {
        return driverName;
    }

    public void setDriverName(String driverName) {
        this.driverName = driverName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPhoneLookupHash() {
        return phoneLookupHash;
    }

    public void setPhoneLookupHash(String phoneLookupHash) {
        this.phoneLookupHash = phoneLookupHash;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(String vehicleId) {
        this.vehicleId = vehicleId;
    }

    public String getRouteId() {
        return routeId;
    }

    public void setRouteId(String routeId) {
        this.routeId = routeId;
    }

    public String getRouteName() {
        return routeName;
    }

    public void setRouteName(String routeName) {
        this.routeName = routeName;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public String getPairingCodeHash() {
        return pairingCodeHash;
    }

    public void setPairingCodeHash(String pairingCodeHash) {
        this.pairingCodeHash = pairingCodeHash;
    }
}
