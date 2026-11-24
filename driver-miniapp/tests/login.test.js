const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const test = require('node:test')

let pageDefinition
let requestOptions
let storedDriverInfo
let redirectedTo
let latestToast
let loginCalls = 0
let existingDriverInfo

global.Page = definition => {
  pageDefinition = definition
}

global.wx = {
  getAccountInfoSync: () => ({ miniProgram: { envVersion: 'develop' } }),
  getStorageSync: () => existingDriverInfo || {},
  removeStorageSync: () => {},
  setStorageSync: (key, value) => {
    if (key === 'driverInfo') storedDriverInfo = value
  },
  showToast: options => { latestToast = options },
  redirectTo: options => { redirectedTo = options.url },
  login: options => {
    loginCalls += 1
    options.success({ code: 'login-code' })
  },
  request: options => {
    requestOptions = options
    const data = options.url.endsWith('/api/driver/me')
      ? {
          driverName: '张师傅',
          vehicleId: 'BUS-01',
          routeId: 'R1',
          routeName: '东门环线'
        }
      : {
          loginToken: 'token-1',
          mockMode: false,
          driver: {
            driverName: '张师傅',
            vehicleId: 'BUS-01',
            routeId: 'R1',
            routeName: '东门环线'
          }
        }
    options.success({
      statusCode: 200,
      data: {
        success: true,
        data
      }
    })
  }
}

require('../pages/login/login.js')

function createPage() {
  return Object.assign({}, pageDefinition, {
    data: Object.assign({}, pageDefinition.data, {
      checkingSession: false,
      logging: false,
      statusMessage: ''
    }),
    setData(update) {
      Object.assign(this.data, update)
    }
  })
}

function resetState() {
  requestOptions = null
  storedDriverInfo = null
  redirectedTo = null
  latestToast = null
  loginCalls = 0
  existingDriverInfo = null
}

test('login page uses WeChat phone authorization button and removes manual credentials', () => {
  const wxml = fs.readFileSync(path.join(__dirname, '..', 'pages', 'login', 'login.wxml'), 'utf8')
  assert.match(wxml, /open-type="getPhoneNumber"/)
  assert.match(wxml, /bindgetphonenumber="onGetPhoneNumber"/)
  assert.doesNotMatch(wxml, /<input/)
  assert.doesNotMatch(wxml, /pairingCode|vehicleId/)
})

test('denied phone authorization stays on login page without calling backend', async () => {
  resetState()
  const page = createPage()

  await page.onGetPhoneNumber({ detail: { errMsg: 'getPhoneNumber:fail user deny' } })

  assert.equal(loginCalls, 0)
  assert.equal(requestOptions, null)
  assert.match(page.data.statusMessage, /取消手机号授权/)
})

test('phone quota error is shown explicitly', async () => {
  resetState()
  const page = createPage()

  await page.onGetPhoneNumber({ detail: { errno: 1400001 } })

  assert.match(latestToast.title, /额度不足/)
  assert.equal(requestOptions, null)
})

test('duplicate click is ignored while phone login is in progress', async () => {
  resetState()
  const page = createPage()
  page.data.logging = true

  await page.onGetPhoneNumber({ detail: { code: 'phone-code' } })

  assert.equal(loginCalls, 0)
  assert.equal(requestOptions, null)
})

test('successful phone authorization sends distinct codes and stores minimal driver session', async () => {
  resetState()
  const page = createPage()

  await page.onGetPhoneNumber({ detail: { code: 'phone-code' } })

  assert.equal(requestOptions.url.endsWith('/api/driver/phone-login'), true)
  assert.deepEqual(requestOptions.data, {
    loginCode: 'login-code',
    phoneCode: 'phone-code'
  })
  assert.equal(storedDriverInfo.loginToken, 'token-1')
  assert.equal(storedDriverInfo.vehicleId, 'BUS-01')
  assert.equal(Object.hasOwn(storedDriverInfo, 'phone'), false)
  assert.equal(redirectedTo, '/pages/dashboard/dashboard')
})

test('existing valid token is checked with me endpoint and restored', async () => {
  resetState()
  existingDriverInfo = { loginToken: 'existing-token', mockMode: false }
  const page = createPage()

  await page.restoreExistingSession()

  assert.equal(requestOptions.url.endsWith('/api/driver/me'), true)
  assert.equal(requestOptions.header['X-Driver-Token'], 'existing-token')
  assert.equal(storedDriverInfo.loginToken, 'existing-token')
  assert.equal(redirectedTo, '/pages/dashboard/dashboard')
})
