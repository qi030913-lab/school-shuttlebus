const { request } = require('../../../common/request')
const { MESSAGES, UPLOAD_THROTTLE_MS } = require('./constants')

module.exports = {
  stopAutoUploadInternal(showToast, message = '') {
    this.clearPendingUploadTimer()
    this.pendingUploadLocation = null

    if (this.data.autoUpload) {
      this.setData({ autoUpload: false })
    }

    if (showToast && message) {
      wx.showToast({ title: message, icon: 'none' })
    }
  },

  async enableAutoUpload({ showUploadToast = true } = {}) {
    if (!this.ensureTripRunning()) {
      return false
    }

    this.stopTestLocationSimulation()

    const trackingReady = await this.startLocationTracking()
    if (!trackingReady) {
      return false
    }

    if (!this.data.autoUpload) {
      this.setData({ autoUpload: true })
    }

    if (this.latestLocation) {
      const success = await this.enqueueUpload(this.latestLocation, true, !showUploadToast)
      if (!success) {
        this.stopLocationTracking()
      }
      return success
    }

    try {
      const location = this.normalizeLocation(await this.getLocation())
      this.latestLocation = location
      this.updateLocationPanel(location)
      const success = await this.enqueueUpload(location, true, !showUploadToast)
      if (!success) {
        this.stopLocationTracking()
      }
      return success
    } catch (error) {
      this.stopAutoUploadInternal(true, MESSAGES.firstLocationFailed)
      this.stopLocationTracking()
      return false
    }
  },

  async uploadOnce() {
    if (!this.ensureTripRunning()) {
      return
    }

    this.stopTestLocationSimulation()

    const hasPermission = await this.ensureLocationPermission()
    if (!hasPermission) {
      wx.showToast({ title: MESSAGES.locationPermissionMissing, icon: 'none' })
      return
    }

    try {
      const location = this.normalizeLocation(await this.getLocation())
      this.latestLocation = location
      this.updateLocationPanel(location)
      await this.uploadLocation(location, false)
    } catch (error) {
      const errMsg = error && error.errMsg ? error.errMsg : ''
      if (this.isLocationServiceError(errMsg)) {
        wx.showToast({ title: MESSAGES.enableGps, icon: 'none' })
        return
      }
      wx.showToast({ title: MESSAGES.locationFailed, icon: 'none' })
    }
  },

  async toggleAutoUpload() {
    if (this.data.autoUpload) {
      this.stopAutoUploadInternal(false)
      this.stopLocationTracking()
      return
    }

    if (!this.ensureTripRunning()) {
      return
    }

    await this.enableAutoUpload({ showUploadToast: true })
  },

  enqueueUpload(location, force, silent) {
    if (!location) {
      return Promise.resolve(false)
    }

    this.latestLocation = location

    if (this.uploading) {
      this.pendingUploadLocation = location
      return Promise.resolve(true)
    }

    const elapsed = Date.now() - this.lastUploadAt
    if (!force && elapsed < UPLOAD_THROTTLE_MS) {
      this.pendingUploadLocation = location
      const waitMs = UPLOAD_THROTTLE_MS - elapsed

      if (!this.pendingUploadTimer) {
        this.pendingUploadTimer = setTimeout(() => {
          this.pendingUploadTimer = null
          const nextLocation = this.pendingUploadLocation
          this.pendingUploadLocation = null
          if (this.data.autoUpload && nextLocation) {
            this.enqueueUpload(nextLocation, true, true)
          }
        }, waitMs)
      }

      return Promise.resolve(true)
    }

    return this.uploadLocation(location, silent)
  },

  async uploadLocation(location, silent) {
    if (!this.isTripRunning()) {
      if (!silent) {
        wx.showToast({ title: MESSAGES.startTripFirst, icon: 'none' })
      }
      return false
    }

    this.uploading = true
    this.lastUploadAt = Date.now()

    try {
      const result = await request('/api/driver/location', 'POST', {
        latitude: location.latitude,
        longitude: location.longitude,
        speed: location.speed || 0
      })

      this.updateLocationPanel(location)
      this.setTripStatus(result && result.status)

      if (!silent) {
        wx.showToast({ title: MESSAGES.uploadSuccess, icon: 'success' })
      }
      return true
    } catch (error) {
      const msg = error && error.message ? error.message : (error && error.msg ? error.msg : MESSAGES.uploadFailed)
      if (this.data.autoUpload) {
        this.stopAutoUploadInternal(true, msg)
        this.stopLocationTracking()
      } else {
        wx.showToast({ title: msg, icon: 'none' })
      }
      return false
    } finally {
      this.uploading = false

      if (this.data.autoUpload && this.pendingUploadLocation && !this.pendingUploadTimer) {
        const nextLocation = this.pendingUploadLocation
        this.pendingUploadLocation = null
        const waitMs = Math.max(0, UPLOAD_THROTTLE_MS - (Date.now() - this.lastUploadAt))
        this.pendingUploadTimer = setTimeout(() => {
          this.pendingUploadTimer = null
          if (this.data.autoUpload && nextLocation) {
            this.enqueueUpload(nextLocation, true, true)
          }
        }, waitMs)
      }
    }
  }
}
