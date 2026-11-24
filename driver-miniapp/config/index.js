const ENV_CONFIG = {
  develop: {
    apiBaseUrl: 'http://127.0.0.1:8080',
    features: {
      enableTestRoute: true,
      enableMockPhoneLogin: false
    }
  },
  trial: {
    apiBaseUrl: 'https://gps.hiwcq.com',
    features: {
      enableTestRoute: false,
      enableMockPhoneLogin: false
    }
  },
  release: {
    apiBaseUrl: 'https://gps.hiwcq.com',
    features: {
      enableTestRoute: false,
      enableMockPhoneLogin: false
    }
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
  tencentMap: {
    directionKey: ''
  },
  features: {
    enableTestRoute: false,
    enableMockPhoneLogin: false
  }
}
const envConfig = ENV_CONFIG[envVersion] || ENV_CONFIG.develop
const localOverride = loadLocalOverride()

const config = Object.assign({}, baseConfig, envConfig, localOverride, {
  tencentMap: Object.assign({}, baseConfig.tencentMap, envConfig.tencentMap || {}, localOverride.tencentMap || {}),
  features: Object.assign({}, baseConfig.features, envConfig.features || {}, localOverride.features || {})
})

module.exports = config
