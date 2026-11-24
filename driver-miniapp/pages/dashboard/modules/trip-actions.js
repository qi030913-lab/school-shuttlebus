const { request } = require('../../../common/request')
const { MESSAGES, TRIP_STATUS_CODE_RUNNING, TRIP_STATUS_CODE_STOPPED } = require('./constants')

module.exports = {
  ensureTripRunning() {
    if (this.isTripRunning()) {
      return true
    }

    wx.showToast({ title: MESSAGES.startTripFirst, icon: 'none' })
    return false
  },

  async startTrip() {
    if (this.isTripRunning()) {
      wx.showToast({ title: MESSAGES.tripStarted, icon: 'none' })
      return
    }

    try {
      this.stopTestLocationSimulation()
      const result = await request('/api/driver/start', 'POST', {})
      this.setTripStatus((result && result.status) || TRIP_STATUS_CODE_RUNNING)
      const autoUploadReady = await this.enableAutoUpload({ showUploadToast: false })
      wx.showToast({
        title: autoUploadReady ? MESSAGES.tripStarted : MESSAGES.tripStartedCheckLocation,
        icon: autoUploadReady ? 'success' : 'none'
      })
    } catch (error) {
      wx.showToast({ title: error.message || error.msg || MESSAGES.tripStartFailed, icon: 'none' })
    }
  },

  async finishTrip({ logoutAfterStop = false } = {}) {
    try {
      this.stopTestLocationSimulation()
      const result = await request('/api/driver/stop', 'POST', {})
      this.stopAutoUploadInternal(false)
      this.stopLocationTracking()

      const hasLocation = result
        && result.latitude !== null
        && result.latitude !== undefined
        && result.longitude !== null
        && result.longitude !== undefined

      if (hasLocation) {
        const location = this.normalizeLocation({
          latitude: result.latitude,
          longitude: result.longitude,
          speed: result.speed || 0
        })
        this.latestLocation = location
        this.updateLocationPanel(location)
      } else {
        this.latestLocation = null
        this.resetLocationPanel()
      }

      this.setTripStatus((result && result.status) || TRIP_STATUS_CODE_STOPPED)

      if (logoutAfterStop) {
        await request('/api/driver/logout', 'POST', {}).catch(() => null)
        wx.removeStorageSync('driverInfo')
        wx.redirectTo({ url: '/pages/login/login' })
        return true
      }

      wx.showToast({ title: MESSAGES.tripStopped, icon: 'success' })
      return true
    } catch (error) {
      wx.showToast({ title: error.message || error.msg || MESSAGES.tripStopFailed, icon: 'none' })
      return false
    }
  },

  async stopTrip() {
    if (!this.ensureTripRunning()) {
      return
    }

    await this.finishTrip()
  },

  async logout() {
    this.stopTestLocationSimulation()
    this.stopAutoUploadInternal(false)
    this.stopLocationTracking()

    if (this.isTripRunning()) {
      await this.finishTrip({ logoutAfterStop: true })
      return
    }

    await request('/api/driver/logout', 'POST', {}).catch(() => null)
    wx.removeStorageSync('driverInfo')
    wx.redirectTo({ url: '/pages/login/login' })
  }
}
