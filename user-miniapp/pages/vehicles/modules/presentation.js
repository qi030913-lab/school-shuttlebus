const {
  resolveVehicleCurrentSpeed,
  buildVehicleMotionSnapshot
} = require('../../../common/vehicleState')
const {
  normalizeCoordinatePair,
  mergeVehicleRecords
} = require('../../shared/modules/vehicle-records')
const {
  formatClock,
  formatUpdateTime,
  buildVehicleStatusPresentation,
  buildVehicleSpeedPresentation,
  buildVehicleCoordinatePresentation
} = require('../../shared/modules/vehicle-display')

module.exports = {
  normalizeCoordinatePair(latitudeValue, longitudeValue) {
    return normalizeCoordinatePair(latitudeValue, longitudeValue)
  },

  isVehicleVisibleToUser(item) {
    return !!(item && String(item.status || '').toUpperCase() === 'RUNNING')
  },

  filterVehicles(vehicles) {
    const list = Array.isArray(vehicles) ? vehicles : []

    if (this.data.detailMode) {
      return list.filter(item => item.vehicleId === this.data.vehicleId && this.isVehicleVisibleToUser(item))
    }

    return list.filter(item => (
      this.isVehicleVisibleToUser(item)
      && (!this.data.routeId || item.routeId === this.data.routeId)
    ))
  },

  mergeVehicles(vehicles) {
    return mergeVehicleRecords(this.latestVehiclesRaw, vehicles)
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
      lastUpdateText: formatClock(new Date())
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

    return {
      ...item,
      ...buildVehicleStatusPresentation(item.status || 'UNKNOWN'),
      ...buildVehicleCoordinatePresentation(latitude, longitude),
      ...buildVehicleSpeedPresentation(speed),
      updateTimeText: formatUpdateTime(item.updateTime)
    }
  }
}
