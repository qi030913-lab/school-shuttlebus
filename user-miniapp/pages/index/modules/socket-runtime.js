module.exports = {
  filterSocketVehicles(vehicles) {
    return vehicles.filter(item => !this.data.currentRouteId || item.routeId === this.data.currentRouteId)
  },

  handleSocketVehicles(vehicles) {
    this.applyVehicles(vehicles)
  },

  handleSocketVehicleUpdate(vehicle) {
    if (!vehicle || !vehicle.vehicleId) {
      return
    }

    if (this.data.currentRouteId && vehicle.routeId !== this.data.currentRouteId) {
      return
    }

    this.applyVehicleUpdate(vehicle)
  },

  handleSocketParseError() {
  },

  setSocketStatus(status) {
    this.socketStatus = status || 'disconnected'
  }
}
