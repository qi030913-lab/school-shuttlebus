function createDashboardTestActionsModule(config) {
  const {
    testLocationIntervalMs,
    messageTestStopped,
    messageTestRoutePreparing,
    messagePlanningRoute,
    messageBuildRouteFailed,
    messageReachedTarget,
    messageTestStartDefault,
    messageTestStartDriving,
    messageTestStartWalking,
    messageTestStartManual,
    messageTestStartFallback
  } = config

  return {
    async toggleTestLocation() {
      if (this.data.testing) {
        this.stopTestLocationSimulation(true, messageTestStopped)
        return
      }

      if (!this.ensureTripRunning()) {
        return
      }

      if (this.testRouteLoading) {
        wx.showToast({ title: messageTestRoutePreparing, icon: 'none' })
        return
      }

      this.stopAutoUploadInternal(false)
      this.stopLocationTracking()
      this.testLocationState = null
      this.testRouteLoading = true

      let routePlan = null
      wx.showLoading({
        title: messagePlanningRoute,
        mask: true
      })

      try {
        routePlan = await this.ensurePlannedTestRouteLocations()
      } finally {
        this.testRouteLoading = false
        wx.hideLoading()
      }

      if (!routePlan || !Array.isArray(routePlan.routeLocations) || !routePlan.routeLocations.length) {
        wx.showToast({ title: messageBuildRouteFailed, icon: 'none' })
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
            this.stopTestLocationSimulation(true, messageTestStopped)
            return
          }

          if (this.hasReachedTestTarget()) {
            this.stopTestLocationSimulation(true, messageReachedTarget)
          }
        } finally {
          this.testUploadRunning = false
        }
      }, testLocationIntervalMs)

      const startMessageMap = {
        driving: messageTestStartDriving,
        walking: messageTestStartWalking,
        manual: messageTestStartManual,
        fallback: messageTestStartFallback
      }

      wx.showToast({
        title: startMessageMap[routePlan.mode] || messageTestStartDefault,
        icon: 'success'
      })
    }
  }
}

module.exports = {
  createDashboardTestActionsModule
}
