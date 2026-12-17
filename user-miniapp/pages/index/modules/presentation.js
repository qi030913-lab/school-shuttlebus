const {
  calculateDistanceMeters,
  resolveVehicleCurrentSpeed,
  buildVehicleMotionSnapshot
} = require('../../../common/vehicleState')
const {
  normalizeCoordinatePair,
  dedupeVehicleRecordsById,
  resolveIncomingVehicleRecords
} = require('../../shared/modules/vehicle-records')
const {
  getVehicleDistanceText,
  buildVehicleSpeedPresentation
} = require('../../shared/modules/vehicle-display')

const MIN_VEHICLE_HEADING_UPDATE_DISTANCE_METERS = 5

module.exports = {
  normalizeCoordinatePair(latitudeValue, longitudeValue, debugSource = '') {
    const normalized = normalizeCoordinatePair(latitudeValue, longitudeValue)

    if (
      debugSource
      && typeof this.logLocationDebug === 'function'
      && normalized.latitude === null
      && normalized.longitude === null
    ) {
      this.logLocationDebug(`${debugSource}-coordinate-invalid`, {
        latitudeValue,
        longitudeValue
      })
    }

    if (
      debugSource
      && typeof this.logLocationDebug === 'function'
      && normalized.latitude !== null
      && normalized.longitude !== null
      && Number(latitudeValue) === normalized.longitude
      && Number(longitudeValue) === normalized.latitude
      && Number(latitudeValue) !== normalized.latitude
    ) {
      this.logLocationDebug(`${debugSource}-coordinate-swapped`, {
        latitudeValue,
        longitudeValue,
        normalizedLatitude: normalized.latitude,
        normalizedLongitude: normalized.longitude
      })
    }

    return normalized
  },

  isVehicleVisibleToUser(item) {
    return !!(item && String(item.status || '').toUpperCase() === 'RUNNING')
  },

  dedupeVehiclesById(vehicles) {
    return dedupeVehicleRecordsById(vehicles)
  },

  resolveIncomingVehicleRecords(vehicles) {
    return resolveIncomingVehicleRecords(vehicles, this.latestVehiclesRaw, this.vehicleMotionMap)
  },

  getVehicleDistanceText(latitude, longitude) {
    return getVehicleDistanceText(this.userLocation, latitude, longitude)
  },

  refreshVehiclePresentation() {
    const vehicles = (Array.isArray(this.data.vehicles) ? this.data.vehicles : [])
      .filter(Boolean)
      .map(item => ({
        ...item,
        distanceText: this.getVehicleDistanceText(item.latitude, item.longitude)
      }))
    const markers = this.mergeVehicleAndUserMarkers(this.vehicleMarkers)

    this.setData({
      vehicles,
      markers,
      polyline: this.buildDistanceLines(vehicles)
    })
  },

  applyVehicles(vehicles) {
    this.latestVehiclesRaw = this.resolveIncomingVehicleRecords(
      this.dedupeVehiclesById(vehicles)
    )
    this.renderVehiclesFromRaw(Date.now())
  },

  applyVehicleUpdate(vehicle) {
    const mergedVehicles = this.dedupeVehiclesById([
      ...(Array.isArray(this.latestVehiclesRaw) ? this.latestVehiclesRaw : []),
      vehicle
    ])
    this.latestVehiclesRaw = this.resolveIncomingVehicleRecords(mergedVehicles)
    this.renderVehiclesFromRaw(Date.now())
  },

  renderVehiclesFromRaw(receivedAt = Date.now()) {
    const visibleVehicles = (Array.isArray(this.latestVehiclesRaw) ? this.latestVehiclesRaw : [])
      .filter(item => this.isVehicleVisibleToUser(item))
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
    const previousVehicleMarkers = Array.isArray(this.vehicleMarkers) ? this.vehicleMarkers : []
    const vehicleMarkers = this.buildVehicleMarkers(decoratedVehicles)
    const shouldAnimateVehicleMarkers = this.hasVehicleMarkerStateChanged(previousVehicleMarkers, vehicleMarkers)
    const useNativeAndroidMarkerAnimation = shouldAnimateVehicleMarkers
      && this.canUseNativeVehicleMarkerAnimation(previousVehicleMarkers, vehicleMarkers)
    const animationDurationMs = shouldAnimateVehicleMarkers
      ? this.resolveVehicleMarkerAnimationDuration(receivedAt)
      : 0
    const userMarker = this.buildUserMarker()
    const distanceLines = this.buildDistanceLines(decoratedVehicles)
    this.vehicleMarkers = vehicleMarkers

    const nextState = {
      vehicles: decoratedVehicles,
      polyline: distanceLines
    }

    if (this.shouldResetMapCenter) {
      const firstVehicle = decoratedVehicles.find(item => item.latitude !== null && item.longitude !== null)
      const firstPoint = this.userLocationConfirmed ? userMarker : (firstVehicle || userMarker)
      if (this.userLocationConfirmed) {
        this.hasCenteredOnUserLocation = true
      }
      nextState.mapLatitude = firstPoint ? firstPoint.latitude : this.getDefaultUserLocation().latitude
      nextState.mapLongitude = firstPoint ? firstPoint.longitude : this.getDefaultUserLocation().longitude
      this.shouldResetMapCenter = false
    }

    if (useNativeAndroidMarkerAnimation) {
      this.lastVehicleMarkerChangeAt = receivedAt
      this.setData(nextState, () => {
        this.animateVehicleMarkersOnAndroid(previousVehicleMarkers, vehicleMarkers, animationDurationMs)
      })
      return
    }

    this.clearVehicleMarkerDataSyncTimer()
    nextState.markers = this.mergeVehicleAndUserMarkers(
      this.isAndroidPlatform()
        ? vehicleMarkers
        : this.buildVehicleAnimationStartMarkers(previousVehicleMarkers, vehicleMarkers),
      userMarker
    )

    this.setData(nextState)

    if (shouldAnimateVehicleMarkers && !this.isAndroidPlatform()) {
      this.lastVehicleMarkerChangeAt = receivedAt
      this.animateVehicleMarkers(previousVehicleMarkers, vehicleMarkers, animationDurationMs)
      return
    }

    this.clearVehicleMarkerAnimation()
  },

  computeVehicleHeading(previousMotion, latitude, longitude) {
    if (
      !previousMotion
      || previousMotion.latitude === null
      || previousMotion.longitude === null
      || latitude === null
      || longitude === null
      || (previousMotion.latitude === latitude && previousMotion.longitude === longitude)
    ) {
      return previousMotion && typeof previousMotion.heading === 'number'
        ? previousMotion.heading
        : 0
    }

    const movedDistanceMeters = calculateDistanceMeters(
      previousMotion.latitude,
      previousMotion.longitude,
      latitude,
      longitude
    )
    if (movedDistanceMeters < MIN_VEHICLE_HEADING_UPDATE_DISTANCE_METERS) {
      return previousMotion && typeof previousMotion.heading === 'number'
        ? previousMotion.heading
        : 0
    }

    const startLatitude = previousMotion.latitude * Math.PI / 180
    const endLatitude = latitude * Math.PI / 180
    const deltaLongitude = (longitude - previousMotion.longitude) * Math.PI / 180
    const y = Math.sin(deltaLongitude) * Math.cos(endLatitude)
    const x = Math.cos(startLatitude) * Math.sin(endLatitude)
      - Math.sin(startLatitude) * Math.cos(endLatitude) * Math.cos(deltaLongitude)
    const bearing = Math.atan2(y, x) * 180 / Math.PI
    return (bearing + 360) % 360
  },

  decorateVehicle(item, receivedAt = Date.now()) {
    const normalizedCoordinate = this.normalizeCoordinatePair(item.latitude, item.longitude)
    const previousMotion = this.vehicleMotionMap[item.vehicleId] || null
    const stabilizedCoordinate = this.stabilizeVehicleCoordinate(
      previousMotion,
      normalizedCoordinate.latitude,
      normalizedCoordinate.longitude,
      item
    )
    const latitude = stabilizedCoordinate.latitude
    const longitude = stabilizedCoordinate.longitude
    const speed = resolveVehicleCurrentSpeed({
      latitude: normalizedCoordinate.latitude,
      longitude: normalizedCoordinate.longitude,
      speed: item.speed,
      updateTime: item.updateTime,
      status: item.status
    }, previousMotion, receivedAt)
    const heading = this.computeVehicleHeading(previousMotion, latitude, longitude)
    this.vehicleMotionMap[item.vehicleId] = buildVehicleMotionSnapshot(
      item,
      latitude,
      longitude,
      speed,
      receivedAt,
      heading,
      normalizedCoordinate.latitude,
      normalizedCoordinate.longitude
    )

    return {
      ...item,
      latitude,
      longitude,
      heading,
      status: item.status || 'UNKNOWN',
      distanceText: this.getVehicleDistanceText(latitude, longitude),
      ...buildVehicleSpeedPresentation(speed)
    }
  }
}
