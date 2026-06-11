const {
  TRIP_STATUS_CODE_IDLE,
  TRIP_STATUS_CODE_RUNNING,
  TRIP_STATUS_CODE_STOPPED,
  TRIP_STATUS_IDLE,
  TRIP_STATUS_RUNNING,
  TRIP_STATUS_STOPPED
} = require('./constants')

module.exports = {
  clearPendingUploadTimer() {
    if (this.pendingUploadTimer) {
      clearTimeout(this.pendingUploadTimer)
      this.pendingUploadTimer = null
    }
  },

  clearTestLocationTimer() {
    if (this.testLocationTimer) {
      clearInterval(this.testLocationTimer)
      this.testLocationTimer = null
    }
  },

  normalizeTripStatus(status) {
    const normalized = String(status || '').toUpperCase()
    if (normalized === TRIP_STATUS_CODE_RUNNING) {
      return TRIP_STATUS_CODE_RUNNING
    }
    if (normalized === TRIP_STATUS_CODE_STOPPED) {
      return TRIP_STATUS_CODE_STOPPED
    }
    return TRIP_STATUS_CODE_IDLE
  },

  setTripStatus(status) {
    const nextStatus = this.normalizeTripStatus(status)
    const statusTextMap = {
      [TRIP_STATUS_CODE_IDLE]: TRIP_STATUS_IDLE,
      [TRIP_STATUS_CODE_RUNNING]: TRIP_STATUS_RUNNING,
      [TRIP_STATUS_CODE_STOPPED]: TRIP_STATUS_STOPPED
    }

    this.setData({
      tripStatusCode: nextStatus,
      tripStatus: statusTextMap[nextStatus] || TRIP_STATUS_IDLE
    })

    return nextStatus
  },

  isTripRunning() {
    return this.data.tripStatusCode === TRIP_STATUS_CODE_RUNNING
  },

  updateLocationPanel(location) {
    if (!location) {
      return
    }

    this.setData({
      latitude: Number(location.latitude).toFixed(6),
      longitude: Number(location.longitude).toFixed(6),
      speed: Number(location.speed || 0).toFixed(2)
    })
  },

  resetLocationPanel() {
    this.setData({
      latitude: '--',
      longitude: '--',
      speed: '--'
    })
  },

  stopTestLocationSimulation(showToast = false, message = '') {
    this.clearTestLocationTimer()
    this.testLocationState = null
    this.testUploadRunning = false

    if (this.data.testing) {
      this.setData({ testing: false })
    }

    if (showToast && message) {
      wx.showToast({ title: message, icon: 'none' })
    }
  }
}
