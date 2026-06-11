module.exports = {
  buildTestLocation(advance = false) {
    if (!this.testLocationState) {
      this.testLocationState = {
        routeLocations: this.buildTestRouteLocations(),
        currentStep: 0
      }
    } else if (advance && this.testLocationState.currentStep < this.testLocationState.routeLocations.length - 1) {
      this.testLocationState = Object.assign({}, this.testLocationState, {
        currentStep: this.testLocationState.currentStep + 1
      })
    }

    return this.testLocationState.routeLocations[this.testLocationState.currentStep]
  },

  hasReachedTestTarget() {
    return !!this.testLocationState
      && this.testLocationState.currentStep >= this.testLocationState.routeLocations.length - 1
  }
}
