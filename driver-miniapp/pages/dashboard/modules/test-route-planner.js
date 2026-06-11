const {
  TENCENT_MAP_DIRECTION_KEY,
  TENCENT_MAP_DIRECTION_MODES
} = require('./constants')

module.exports = {
  requestTencentDirectionRoute(mode) {
    const [startPoint, targetPoint] = this.buildBaseTestRoutePoints()

    return new Promise((resolve, reject) => {
      wx.request({
        url: `https://apis.map.qq.com/ws/direction/v1/${mode}/`,
        method: 'GET',
        data: {
          from: `${startPoint.latitude},${startPoint.longitude}`,
          to: `${targetPoint.latitude},${targetPoint.longitude}`,
          key: TENCENT_MAP_DIRECTION_KEY
        },
        success: res => {
          const body = res.data || {}
          const status = Number(body.status)
          const routes = body.result && Array.isArray(body.result.routes) ? body.result.routes : []
          const route = routes[0] || null
          const routePoints = route ? this.decodeTencentPolyline(route.polyline) : []

          if (res.statusCode >= 400 || status !== 0 || routePoints.length < 2) {
            reject(body)
            return
          }

          resolve({
            mode,
            routePoints
          })
        },
        fail: err => reject(err)
      })
    })
  },

  async ensurePlannedTestRouteLocations() {
    if (
      this.testRouteCache
      && Array.isArray(this.testRouteCache.routeLocations)
      && this.testRouteCache.routeLocations.length > 1
    ) {
      return this.testRouteCache
    }

    let lastError = null

    for (let index = 0; index < TENCENT_MAP_DIRECTION_MODES.length; index += 1) {
      const mode = TENCENT_MAP_DIRECTION_MODES[index]

      try {
        const route = await this.requestTencentDirectionRoute(mode)
        const routeLocations = this.buildLocationsFromRoutePoints(route.routePoints)

        if (routeLocations.length > 1) {
          this.testRouteCache = {
            mode,
            routeLocations
          }
          return this.testRouteCache
        }
      } catch (error) {
        lastError = error
      }
    }

    return {
      mode: 'manual',
      routeLocations: this.buildTestRouteLocations(),
      error: lastError
    }
  }
}
