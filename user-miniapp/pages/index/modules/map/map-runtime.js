const VEHICLE_MAP_ID = 'vehicleMap'
const VEHICLE_MARKER_SYNC_BUFFER_MS = 80

module.exports = {
  onReady() {
    this.ensureMapContext()
  },

  ensureMapContext() {
    if (this.mapContext || typeof wx.createMapContext !== 'function') {
      return this.mapContext
    }

    try {
      this.mapContext = wx.createMapContext(VEHICLE_MAP_ID, this)
    } catch (error) {
      this.logLocationDebug('wx.createMapContext.fail', this.toDebugError(error))
      this.mapContext = null
    }

    return this.mapContext
  },

  mergeVehicleAndUserMarkers(vehicleMarkers, userMarker = this.buildUserMarker()) {
    const nextVehicleMarkers = Array.isArray(vehicleMarkers)
      ? vehicleMarkers.filter(Boolean)
      : []
    return userMarker ? [...nextVehicleMarkers, userMarker] : nextVehicleMarkers
  },

  syncVehicleMarkersToData() {
    this.setData({
      markers: this.mergeVehicleAndUserMarkers(this.vehicleMarkers)
    })
  },

  scheduleVehicleMarkerDataSync(delayMs = 0) {
    this.clearVehicleMarkerDataSyncTimer()
    const version = this.vehicleMarkerDataSyncVersion + 1
    this.vehicleMarkerDataSyncVersion = version
    const syncDelayMs = Math.max(0, Number(delayMs) || 0) + VEHICLE_MARKER_SYNC_BUFFER_MS

    this.vehicleMarkerDataSyncTimer = setTimeout(() => {
      if (this.vehicleMarkerDataSyncVersion !== version) {
        return
      }
      this.vehicleMarkerDataSyncTimer = null
      this.syncVehicleMarkersToData()
    }, syncDelayMs)
  }
}
