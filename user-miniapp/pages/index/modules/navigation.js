module.exports = {
  goToVehicleDetail(e) {
    const { vehicleId } = e.currentTarget.dataset || {}
    if (!vehicleId) {
      return
    }

    const query = [
      `vehicleId=${encodeURIComponent(vehicleId)}`,
      `routeId=${encodeURIComponent(this.data.currentRouteId || '')}`,
      `routeName=${encodeURIComponent(this.data.routeName || '')}`,
      `serviceTime=${encodeURIComponent(this.data.routeServiceTime || '')}`
    ].join('&')

    wx.navigateTo({
      url: `/pages/vehicles/index?${query}`
    })
  }
}
