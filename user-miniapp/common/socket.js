const { WS_URL } = require('./request')

function normalizeSocketPayload(body) {
  const payload = body && typeof body === 'object' ? body : {}
  const data = payload.data

  if (payload.type === 'vehicle_update' && payload.vehicle && typeof payload.vehicle === 'object') {
    return {
      type: 'vehicle_update',
      vehicle: payload.vehicle,
      raw: payload
    }
  }

  if (Array.isArray(payload.vehicles)) {
    return {
      type: 'vehicles_snapshot',
      vehicles: payload.vehicles,
      raw: payload
    }
  }

  if (Array.isArray(data)) {
    return {
      type: 'vehicles_snapshot',
      vehicles: data,
      raw: payload
    }
  }

  if (data && typeof data === 'object') {
    if (data.type === 'vehicle_update' && data.vehicle && typeof data.vehicle === 'object') {
      return {
        type: 'vehicle_update',
        vehicle: data.vehicle,
        raw: payload
      }
    }

    if (Array.isArray(data.vehicles)) {
      return {
        type: 'vehicles_snapshot',
        vehicles: data.vehicles,
        raw: payload
      }
    }
  }

  return {
    type: 'unknown',
    raw: payload
  }
}

module.exports = {
  clearSocketReconnectTimer() {
    if (this.socketReconnectTimer) {
      clearTimeout(this.socketReconnectTimer)
      this.socketReconnectTimer = null
    }
  },

  scheduleSocketReconnect() {
    const retryBaseMs = Number(this.socketRetryBaseMs) || 2000
    const retryMaxMs = Number(this.socketRetryMaxMs) || 15000

    if (this.socketClosedByUser || this.socketReconnectTimer) {
      return
    }

    this.socketRetryCount += 1
    this.setSocketStatus('reconnecting')

    const delay = Math.min(retryMaxMs, retryBaseMs * this.socketRetryCount)
    this.socketReconnectTimer = setTimeout(() => {
      this.socketReconnectTimer = null
      if (!this.socketClosedByUser) {
        this.connectSocket()
      }
    }, delay)
  },

  connectSocket() {
    this.clearSocketReconnectTimer()
    this.setSocketStatus(this.socketRetryCount > 0 ? 'reconnecting' : 'connecting')

    const socketTask = wx.connectSocket({ url: WS_URL })
    this.socketTask = socketTask

    socketTask.onOpen(() => {
      if (this.socketTask !== socketTask) {
        return
      }
      this.socketRetryCount = 0
      this.setSocketStatus('connected')
    })

    socketTask.onMessage((res) => {
      if (this.socketTask !== socketTask) {
        return
      }

      try {
        const body = JSON.parse(res.data)
        const payload = normalizeSocketPayload(body)

        if (payload.type === 'vehicle_update' && typeof this.handleSocketVehicleUpdate === 'function') {
          this.handleSocketVehicleUpdate(payload.vehicle, res, payload.raw)
          return
        }

        if (payload.type === 'vehicles_snapshot') {
          const filtered = typeof this.filterSocketVehicles === 'function'
            ? this.filterSocketVehicles(payload.vehicles)
            : payload.vehicles

          if (typeof this.handleSocketVehicles === 'function') {
            this.handleSocketVehicles(filtered, res, payload.raw)
          }
        }
      } catch (error) {
        if (typeof this.handleSocketParseError === 'function') {
          this.handleSocketParseError(error, res)
          return
        }
      }
    })

    socketTask.onError(() => {
      if (this.socketTask !== socketTask) {
        return
      }
      this.setSocketStatus('reconnecting')
    })

    socketTask.onClose(() => {
      if (this.socketTask !== socketTask) {
        return
      }
      this.socketTask = null
      if (this.socketClosedByUser) {
        this.setSocketStatus('disconnected')
        return
      }
      this.scheduleSocketReconnect()
    })
  }
}
