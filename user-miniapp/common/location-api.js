function callWxApi(apiName, options = {}) {
  return new Promise((resolve, reject) => {
    const api = wx[apiName]
    if (typeof api !== 'function') {
      reject(new Error(`${apiName}-unavailable`))
      return
    }

    api({
      ...options,
      success: resolve,
      fail: reject
    })
  })
}

function getPrivacySetting() {
  if (typeof wx.getPrivacySetting !== 'function') {
    return Promise.resolve({ supported: false })
  }

  return callWxApi('getPrivacySetting')
}

function getSetting() {
  return callWxApi('getSetting')
}

function authorizeLocation() {
  return callWxApi('authorize', {
    scope: 'scope.userLocation'
  })
}

function getLocation() {
  return callWxApi('getLocation', {
    type: 'gcj02'
  })
}

module.exports = {
  getPrivacySetting,
  getSetting,
  authorizeLocation,
  getLocation
}
