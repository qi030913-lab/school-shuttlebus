const socketModule = require('../../common/socket')
const pageHelpers = require('../../common/pageHelpers')
const runtimeModule = require('./modules/runtime')
const socketRuntimeModule = require('./modules/socket-runtime')
const overviewRuntimeModule = require('./modules/overview-runtime')
const presentationModule = require('./modules/presentation')

module.exports = Object.assign(
  {},
  { data: runtimeModule.createVehiclesData() },
  runtimeModule,
  socketModule,
  socketRuntimeModule,
  pageHelpers,
  overviewRuntimeModule,
  presentationModule
)
