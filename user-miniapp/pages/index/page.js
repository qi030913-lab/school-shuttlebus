const socketModule = require('../../common/socket')
const pageHelpers = require('../../common/pageHelpers')
const runtimeModule = require('./modules/runtime')
const socketRuntimeModule = require('./modules/socket-runtime')
const locationRuntimeModule = require('./modules/location-runtime')
const overviewRuntimeModule = require('./modules/overview-runtime')
const navigationModule = require('./modules/navigation')
const presentationModule = require('./modules/presentation')
const markerFactoryModule = require('./modules/map/marker-factory')
const markerClusterModule = require('./modules/map/marker-cluster')
const markerAnimatorModule = require('./modules/map/marker-animator')
const mapRuntimeModule = require('./modules/map/map-runtime')

module.exports = Object.assign(
  {},
  { data: runtimeModule.createIndexData() },
  runtimeModule,
  socketModule,
  socketRuntimeModule,
  locationRuntimeModule,
  pageHelpers,
  overviewRuntimeModule,
  navigationModule,
  presentationModule,
  markerFactoryModule,
  markerClusterModule,
  markerAnimatorModule,
  mapRuntimeModule
)
