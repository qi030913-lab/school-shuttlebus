const { MESSAGES, TEST_LOCATION_INTERVAL_MS } = require('./constants')

module.exports = {
  async toggleTestLocation() {
    if (!this.data.showTestRoute) {
      wx.showToast({ title: '当前环境未开放测试路线', icon: 'none' })
      return
    }

    if (this.data.testing) {
      this.stopTestLocationSimulation(true, MESSAGES.testStopped)
      return
    }

    if (!this.ensureTripRunning()) {
      return
    }

    if (this.testRouteLoading) {
      wx.showToast({ title: MESSAGES.testRoutePreparing, icon: 'none' })
      return
    }

    this.stopAutoUploadInternal(false)
    this.stopLocationTracking()
    this.testLocationState = null
    this.testRouteLoading = true

    let routePlan = null
    wx.showLoading({
      title: MESSAGES.planningRoute,
      mask: true
    })

    try {
      routePlan = await this.ensurePlannedTestRouteLocations()
    } finally {
      this.testRouteLoading = false
      wx.hideLoading()
    }

    if (!routePlan || !Array.isArray(routePlan.routeLocations) || !routePlan.routeLocations.length) {
      wx.showToast({ title: MESSAGES.buildRouteFailed, icon: 'none' })
      return
    }

    this.testLocationState = {
      routeLocations: routePlan.routeLocations,
      currentStep: 0
    }

    const firstLocation = this.buildTestLocation(false)
    this.latestLocation = firstLocation
    this.updateLocationPanel(firstLocation)
    this.setData({ testing: true })

    const firstUploadSuccess = await this.uploadLocation(firstLocation, true)
    if (!firstUploadSuccess) {
      this.stopTestLocationSimulation()
      return
    }

    this.testLocationTimer = setInterval(async () => {
      if (!this.data.testing || this.testUploadRunning) {
        return
      }

      this.testUploadRunning = true

      try {
        const nextLocation = this.buildTestLocation(true)
        this.latestLocation = nextLocation
        this.updateLocationPanel(nextLocation)

        const success = await this.uploadLocation(nextLocation, true)
        if (!success) {
          this.stopTestLocationSimulation(true, MESSAGES.testStopped)
          return
        }

        if (this.hasReachedTestTarget()) {
          this.stopTestLocationSimulation(true, MESSAGES.reachedTarget)
        }
      } finally {
        this.testUploadRunning = false
      }
    }, TEST_LOCATION_INTERVAL_MS)

    const startMessageMap = {
      driving: MESSAGES.testStartDriving,
      walking: MESSAGES.testStartWalking,
      manual: MESSAGES.testStartManual,
      fallback: MESSAGES.testStartFallback
    }

    wx.showToast({
      title: startMessageMap[routePlan.mode] || MESSAGES.testStartDefault,
      icon: 'success'
    })
  }
}
