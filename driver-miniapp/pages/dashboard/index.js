const stateHelpers = require('./modules/state-helpers')
const runtimeModule = require('./modules/runtime')
const locationTrackingModule = require('./modules/location-tracking')
const tripActionsModule = require('./modules/trip-actions')
const uploadActionsModule = require('./modules/upload-actions')
const testRouteSamplerModule = require('./modules/test-route-sampler')
const testRoutePlannerModule = require('./modules/test-route-planner')
const testRouteStateModule = require('./modules/test-route-state')
const testActionsModule = require('./modules/test-actions')
const {
  createDashboardData
} = require('./modules/constants')

module.exports = Object.assign(
  {},
  { data: createDashboardData() },
  stateHelpers,
  runtimeModule,
  locationTrackingModule,
  tripActionsModule,
  uploadActionsModule,
  testRouteSamplerModule,
  testRoutePlannerModule,
  testRouteStateModule,
  testActionsModule
)
