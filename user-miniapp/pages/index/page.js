const socketModule = require('../../common/socket')
const pageHelpers = require('../../common/pageHelpers')
const vehiclePresentationModule = require('../../common/indexVehiclePresentation')
const indexMapModule = require('../../common/indexMap')
const runtimeModule = require('./modules/runtime')
const socketRuntimeModule = require('./modules/socket-runtime')
const locationRuntimeModule = require('./modules/location-runtime')
const overviewRuntimeModule = require('./modules/overview-runtime')
const navigationModule = require('./modules/navigation')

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
  vehiclePresentationModule,
  indexMapModule
)
