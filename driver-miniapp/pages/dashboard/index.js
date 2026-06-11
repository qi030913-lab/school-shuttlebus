const { request } = require('../../common/request')
const { createDashboardActionsModule } = require('../../common/dashboardActions')
const { createDashboardTestRouteModule } = require('../../common/testRoute')
const stateHelpers = require('./modules/state-helpers')
const runtimeModule = require('./modules/runtime')
const locationTrackingModule = require('./modules/location-tracking')
const {
  UPLOAD_THROTTLE_MS,
  TEST_START_LATITUDE,
  TEST_START_LONGITUDE,
  TEST_TARGET_LATITUDE,
  TEST_TARGET_LONGITUDE,
  TEST_LOCATION_INTERVAL_MS,
  TEST_ROUTE_DEFAULT_SPEED,
  TEST_ROUTE_SAMPLE_DISTANCE_METERS,
  TEST_MANUAL_ROUTE_POINTS,
  TENCENT_MAP_DIRECTION_KEY,
  TENCENT_MAP_DIRECTION_MODES,
  TRIP_STATUS_CODE_RUNNING,
  TRIP_STATUS_RUNNING,
  TRIP_STATUS_STOPPED,
  MESSAGES,
  createDashboardData
} = require('./modules/constants')

const testRouteModule = createDashboardTestRouteModule({
  testStartLatitude: TEST_START_LATITUDE,
  testStartLongitude: TEST_START_LONGITUDE,
  testTargetLatitude: TEST_TARGET_LATITUDE,
  testTargetLongitude: TEST_TARGET_LONGITUDE,
  testLocationIntervalMs: TEST_LOCATION_INTERVAL_MS,
  testRouteDefaultSpeed: TEST_ROUTE_DEFAULT_SPEED,
  testRouteSampleDistanceMeters: TEST_ROUTE_SAMPLE_DISTANCE_METERS,
  testManualRoutePoints: TEST_MANUAL_ROUTE_POINTS,
  tencentMapDirectionKey: TENCENT_MAP_DIRECTION_KEY,
  tencentMapDirectionModes: TENCENT_MAP_DIRECTION_MODES
})

const actionsModule = createDashboardActionsModule({
  request,
  uploadThrottleMs: UPLOAD_THROTTLE_MS,
  testLocationIntervalMs: TEST_LOCATION_INTERVAL_MS,
  tripStatusRunningCode: TRIP_STATUS_CODE_RUNNING,
  tripStatusRunning: TRIP_STATUS_RUNNING,
  tripStatusStopped: TRIP_STATUS_STOPPED,
  messageFirstLocationFailed: MESSAGES.firstLocationFailed,
  messageTripStarted: MESSAGES.tripStarted,
  messageTripStartedCheckLocation: MESSAGES.tripStartedCheckLocation,
  messageTripStartFailed: MESSAGES.tripStartFailed,
  messageTripStopped: MESSAGES.tripStopped,
  messageTripStopFailed: MESSAGES.tripStopFailed,
  messageStartTripFirst: MESSAGES.startTripFirst,
  messageLocationPermissionMissing: MESSAGES.locationPermissionMissing,
  messageEnableGps: MESSAGES.enableGps,
  messageLocationFailed: MESSAGES.locationFailed,
  messageTestStopped: MESSAGES.testStopped,
  messageTestRoutePreparing: MESSAGES.testRoutePreparing,
  messagePlanningRoute: MESSAGES.planningRoute,
  messageBuildRouteFailed: MESSAGES.buildRouteFailed,
  messageReachedTarget: MESSAGES.reachedTarget,
  messageTestStartDefault: MESSAGES.testStartDefault,
  messageTestStartDriving: MESSAGES.testStartDriving,
  messageTestStartWalking: MESSAGES.testStartWalking,
  messageTestStartManual: MESSAGES.testStartManual,
  messageTestStartFallback: MESSAGES.testStartFallback,
  messageUploadSuccess: MESSAGES.uploadSuccess,
  messageUploadFailed: MESSAGES.uploadFailed
})

module.exports = Object.assign(
  {},
  { data: createDashboardData() },
  stateHelpers,
  runtimeModule,
  locationTrackingModule,
  testRouteModule,
  actionsModule
)
