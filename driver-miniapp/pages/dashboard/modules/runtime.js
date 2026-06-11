const { request } = require('../../../common/request')
const { MESSAGES, TRIP_STATUS_CODE_IDLE } = require('./constants')

module.exports = {
  async onLoad() {
    const driverInfo = wx.getStorageSync('driverInfo') || {}
    if (!driverInfo.loginToken) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }

    this.setData({
      driverName: driverInfo.driverName || '',
      vehicleId: driverInfo.vehicleId || '',
      routeId: driverInfo.routeId || '',
      routeName: driverInfo.routeName || '',
      mockMode: !!driverInfo.mockMode
    })

    this.latestLocation = null
    this.pendingUploadLocation = null
    this.pendingUploadTimer = null
    this.uploading = false
    this.lastUploadAt = 0
    this.locationTrackingStarted = false
    this.locationChangeHandler = null
    this.testLocationTimer = null
    this.testLocationState = null
    this.testUploadRunning = false
    this.testRouteCache = null
    this.testRouteLoading = false

    try {
      const me = await request('/api/driver/me')
      this.setData({
        driverName: me.driverName || '',
        vehicleId: me.vehicleId || '',
        routeId: me.routeId || '',
        routeName: me.routeName || this.data.routeName
      })
      await this.restoreRuntimeState()
    } catch (error) {
      wx.showToast({ title: MESSAGES.loginExpired, icon: 'none' })
      wx.removeStorageSync('driverInfo')
      wx.redirectTo({ url: '/pages/login/login' })
    }
  },

  onShow() {
    if (this.data.autoUpload && !this.locationTrackingStarted) {
      this.resumeAutoUploadAfterShow()
    }
  },

  onHide() {
  },

  onUnload() {
    this.stopTestLocationSimulation()
    this.stopAutoUploadInternal(false)
    this.stopLocationTracking()
  },

  async resumeAutoUploadAfterShow() {
    if (!this.data.autoUpload || this.locationTrackingStarted) {
      return
    }

    await this.enableAutoUpload({ showUploadToast: false })
  },

  async restoreRuntimeState() {
    if (!this.data.vehicleId) {
      this.setTripStatus(TRIP_STATUS_CODE_IDLE)
      this.resetLocationPanel()
      return
    }

    try {
      const runtime = await request(`/api/user/vehicles/${encodeURIComponent(this.data.vehicleId)}`)
      if (!runtime || !runtime.vehicleId) {
        this.setTripStatus(TRIP_STATUS_CODE_IDLE)
        this.resetLocationPanel()
        return
      }

      const hasLocation = runtime.latitude !== null
        && runtime.latitude !== undefined
        && runtime.longitude !== null
        && runtime.longitude !== undefined

      if (hasLocation) {
        const location = this.normalizeLocation({
          latitude: runtime.latitude,
          longitude: runtime.longitude,
          speed: runtime.speed || 0
        })
        this.latestLocation = location
        this.updateLocationPanel(location)
      } else {
        this.latestLocation = null
        this.resetLocationPanel()
      }

      this.setTripStatus(runtime.status)
      this.setData({
        routeId: runtime.routeId || this.data.routeId,
        routeName: runtime.routeName || this.data.routeName
      })
    } catch (error) {
      this.latestLocation = null
      this.setTripStatus(TRIP_STATUS_CODE_IDLE)
      this.resetLocationPanel()
    }
  }
}
