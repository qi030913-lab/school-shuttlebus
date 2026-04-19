const {
  parseUpdateTimeToTimestamp,
  resolveVehicleCurrentSpeed,
  buildVehicleMotionSnapshot
} = require('./vehicleState')

module.exports = {
  isVehicleVisibleToUser(item) {
    return !!(item && String(item.status || '').toUpperCase() === 'RUNNING')
  },

  filterVehicles(vehicles) {
    const list = Array.isArray(vehicles) ? vehicles : []

    if (this.data.detailMode) {
      return list.filter(item => item.vehicleId === this.data.vehicleId && this.isVehicleVisibleToUser(item))
    }

    return list.filter(item => this.isVehicleVisibleToUser(item) && (!this.data.routeId || item.routeId === this.data.routeId))
  },

  shouldReplaceVehicleRecord(currentItem, nextItem) {
    const currentUpdateAt = parseUpdateTimeToTimestamp(currentItem && currentItem.updateTime)
    const nextUpdateAt = parseUpdateTimeToTimestamp(nextItem && nextItem.updateTime)

    if (currentUpdateAt !== null && nextUpdateAt !== null && currentUpdateAt !== nextUpdateAt) {
      return nextUpdateAt > currentUpdateAt
    }

    if (currentUpdateAt === null && nextUpdateAt !== null) {
      return true
    }

    if (currentUpdateAt !== null && nextUpdateAt === null) {
      return false
    }

    return true
  },

  mergeVehicles(vehicles) {
    const mergedMap = {}

    ;(Array.isArray(this.latestVehiclesRaw) ? this.latestVehiclesRaw : []).forEach((item) => {
      if (item && item.vehicleId) {
        mergedMap[String(item.vehicleId)] = item
      }
    })

    ;(Array.isArray(vehicles) ? vehicles : []).forEach((item) => {
      if (!item || !item.vehicleId) {
        return
      }

      const key = String(item.vehicleId)
      const currentItem = mergedMap[key]
      if (!currentItem || this.shouldReplaceVehicleRecord(currentItem, item)) {
        mergedMap[key] = item
      }
    })

    return Object.values(mergedMap)
  },

  applyVehicles(vehicles) {
    this.latestVehiclesRaw = []
    this.latestVehiclesRaw = this.mergeVehicles(vehicles)
    this.renderVehiclesFromRaw(Date.now())
  },

  applyVehicleUpdate(vehicle) {
    this.latestVehiclesRaw = this.mergeVehicles([vehicle])
    this.renderVehiclesFromRaw(Date.now())
  },

  renderVehiclesFromRaw(receivedAt = Date.now()) {
    const visibleVehicles = this.filterVehicles(this.latestVehiclesRaw)
    const nextVehicleIds = {}
    visibleVehicles.forEach((item) => {
      if (item && item.vehicleId) {
        nextVehicleIds[item.vehicleId] = true
      }
    })
    Object.keys(this.vehicleMotionMap).forEach((vehicleId) => {
      if (!nextVehicleIds[vehicleId]) {
        delete this.vehicleMotionMap[vehicleId]
      }
    })
    const decoratedVehicles = visibleVehicles.map(item => this.decorateVehicle(item, receivedAt))
    this.setData({
      vehicles: decoratedVehicles,
      lastUpdateText: this.formatClock(new Date())
    })
  },

  decorateVehicle(item, receivedAt = Date.now()) {
    const { latitude, longitude } = this.normalizeCoordinatePair(item.latitude, item.longitude)
    const previousMotion = this.vehicleMotionMap[item.vehicleId] || null
    const speed = resolveVehicleCurrentSpeed({
      latitude,
      longitude,
      speed: item.speed,
      updateTime: item.updateTime,
      status: item.status
    }, previousMotion, receivedAt)
    this.vehicleMotionMap[item.vehicleId] = buildVehicleMotionSnapshot(
      item,
      latitude,
      longitude,
      speed,
      receivedAt
    )
    const status = item.status || 'UNKNOWN'
    const statusTextMap = {
      RUNNING: '运行中',
      STOPPED: '已收车',
      UNKNOWN: '待更新'
    }
    const statusClassMap = {
      RUNNING: 'vehicle-status-running',
      STOPPED: 'vehicle-status-stopped',
      UNKNOWN: 'vehicle-status-idle'
    }

    return {
      ...item,
      status,
      statusText: statusTextMap[status] || '待更新',
      statusClass: statusClassMap[status] || 'vehicle-status-idle',
      latitudeText: this.formatCoordinateText(latitude),
      longitudeText: this.formatCoordinateText(longitude),
      coordinateStateText: latitude !== null && longitude !== null ? '已定位' : '未定位',
      speedText: `${Number(speed || 0).toFixed(1)} m/s`,
      updateTimeText: this.formatUpdateTime(item.updateTime)
    }
  }
}
