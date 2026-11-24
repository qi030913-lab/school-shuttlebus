const ENV_CONFIG = {
  develop: {
    apiBaseUrl: 'http://127.0.0.1:8080',
    vehicleSocketUrl: 'ws://127.0.0.1:8080/ws/vehicles'
  },
  trial: {
    apiBaseUrl: 'https://gps.hiwcq.com',
    vehicleSocketUrl: 'wss://gps.hiwcq.com/ws/vehicles'
  },
  release: {
    apiBaseUrl: 'https://gps.hiwcq.com',
    vehicleSocketUrl: 'wss://gps.hiwcq.com/ws/vehicles'
  }
}

function resolveEnvVersion() {
  if (typeof wx === 'undefined' || typeof wx.getAccountInfoSync !== 'function') {
    return 'develop'
  }

  try {
    const info = wx.getAccountInfoSync()
    const envVersion = info && info.miniProgram && info.miniProgram.envVersion
    return envVersion || 'develop'
  } catch (error) {
    return 'develop'
  }
}

function loadLocalOverride() {
  try {
    return require('./local')
  } catch (error) {
    if (error && /Cannot find module/.test(error.message || '')) {
      return {}
    }
    throw error
  }
}

const envVersion = resolveEnvVersion()
const baseConfig = {
  envVersion,
  apiBaseUrl: 'http://127.0.0.1:8080',
  vehicleSocketUrl: 'ws://127.0.0.1:8080/ws/vehicles'
}
const envConfig = ENV_CONFIG[envVersion] || ENV_CONFIG.develop
const localOverride = loadLocalOverride()

module.exports = Object.assign({}, baseConfig, envConfig, localOverride)
