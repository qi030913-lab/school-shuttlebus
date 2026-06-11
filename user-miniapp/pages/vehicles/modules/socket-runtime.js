module.exports = {
  filterSocketVehicles(vehicles) {
    return this.filterVehicles(vehicles)
  },

  handleSocketVehicles(vehicles) {
    this.applyVehicles(vehicles)
  },

  handleSocketVehicleUpdate(vehicle) {
    if (!vehicle || !vehicle.vehicleId) {
      return
    }

    if (this.data.detailMode) {
      if (vehicle.vehicleId !== this.data.vehicleId) {
        return
      }
    } else if (this.data.routeId && vehicle.routeId !== this.data.routeId) {
      return
    }

    this.applyVehicleUpdate(vehicle)
  },

  handleSocketParseError() {
  },

  setSocketStatus(status) {
    const statusMap = {
      connecting: {
        text: '实时连接中',
        className: 'status-connecting'
      },
      connected: {
        text: '实时已连接',
        className: 'status-connected'
      },
      reconnecting: {
        text: '正在重连',
        className: 'status-reconnecting'
      },
      disconnected: {
        text: '实时已断开',
        className: 'status-disconnected'
      }
    }

    const current = statusMap[status] || statusMap.disconnected
    this.setData({
      socketStatusText: current.text,
      socketStatusClass: current.className
    })
  }
}
