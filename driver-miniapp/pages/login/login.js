const { request } = require('../../common/request')
const config = require('../../config/index')

function wxLogin() {
  return new Promise((resolve, reject) => {
    wx.login({ success: resolve, fail: reject })
  })
}

Page({
  data: {
    logging: false,
    checkingSession: true,
    statusMessage: '正在确认登录状态…',
    showMockPhoneLogin: config.envVersion === 'develop'
      && !!(config.features && config.features.enableMockPhoneLogin)
  },

  async onLoad() {
    await this.restoreExistingSession()
  },

  async restoreExistingSession() {
    const driverInfo = wx.getStorageSync('driverInfo') || {}
    if (!driverInfo.loginToken) {
      this.setData({ checkingSession: false, statusMessage: '' })
      return
    }

    try {
      const driver = await request('/api/driver/me')
      this.saveDriverSession(driverInfo.loginToken, driverInfo.mockMode, driver)
      wx.redirectTo({ url: '/pages/dashboard/dashboard' })
    } catch (error) {
      wx.removeStorageSync('driverInfo')
      this.setData({ checkingSession: false, statusMessage: '登录已过期，请重新验证手机号' })
    }
  },

  async onGetPhoneNumber(event) {
    if (this.data.logging || this.data.checkingSession) {
      return
    }

    const detail = (event && event.detail) || {}
    if (!detail.code) {
      const message = this.resolvePhoneAuthorizationError(detail)
      this.setData({ statusMessage: message })
      wx.showToast({ title: message, icon: 'none' })
      return
    }

    await this.completePhoneLogin(detail.code)
  },

  async loginWithMockPhone() {
    if (this.data.logging || this.data.checkingSession || !this.data.showMockPhoneLogin) {
      return
    }
    await this.completePhoneLogin('mock-phone:13800000001')
  },

  async completePhoneLogin(phoneCode) {
    this.setData({ logging: true, statusMessage: '正在核验司机身份…' })
    try {
      const loginResult = await wxLogin()
      if (!loginResult.code) {
        throw new Error('未获取到微信登录凭证，请重试')
      }

      const result = await request('/api/driver/phone-login', 'POST', {
        loginCode: loginResult.code,
        phoneCode
      })
      const driver = result.driver || {}
      this.saveDriverSession(result.loginToken, !!result.mockMode, driver)
      this.setData({ statusMessage: '验证成功，正在进入司机面板…' })
      wx.showToast({
        title: result.mockMode ? '开发登录成功' : '登录成功',
        icon: 'success'
      })
      wx.redirectTo({ url: '/pages/dashboard/dashboard' })
    } catch (error) {
      const message = this.resolveRequestError(error)
      this.setData({ statusMessage: message })
      wx.showToast({ title: message, icon: 'none' })
    } finally {
      this.setData({ logging: false })
    }
  },

  saveDriverSession(loginToken, mockMode, driver) {
    wx.setStorageSync('driverInfo', {
      loginToken,
      mockMode: !!mockMode,
      driverName: driver.driverName || '',
      vehicleId: driver.vehicleId || '',
      routeId: driver.routeId || '',
      routeName: driver.routeName || ''
    })
  },

  resolvePhoneAuthorizationError(detail) {
    if (Number(detail.errno) === 1400001) {
      return '手机号验证额度不足，请联系管理员'
    }
    const errorMessage = detail.errMsg || ''
    if (/deny|cancel/i.test(errorMessage)) {
      return '你已取消手机号授权，暂时无法登录司机端'
    }
    return '未获得手机号授权，请重新点击登录'
  },

  resolveRequestError(error) {
    return (error && (error.message || error.msg || error.errMsg)) || '登录失败，请稍后重试'
  }
})
