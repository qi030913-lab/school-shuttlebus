const { tencentMap, features } = require('../../../config/index')

const UPLOAD_THROTTLE_MS = 1000

// 测试数据1 北门到双体 线下演示
const TEST_START_LATITUDE = 36.244498
const TEST_START_LONGITUDE = 117.287531
const TEST_TARGET_LATITUDE = 36.241457
const TEST_TARGET_LONGITUDE = 117.291047

// 测试数据2 南门到育英 线上演示
// const TEST_START_LATITUDE = 36.239910
// const TEST_START_LONGITUDE = 117.287131
// const TEST_TARGET_LATITUDE = 36.239671
// const TEST_TARGET_LONGITUDE = 117.292507

const TEST_LOCATION_INTERVAL_MS = 1000
const TEST_ROUTE_SAMPLE_DISTANCE_METERS = 15
const TEST_ROUTE_DEFAULT_SPEED = Number(
  (TEST_ROUTE_SAMPLE_DISTANCE_METERS * 1000 / TEST_LOCATION_INTERVAL_MS).toFixed(2)
)
const TEST_MANUAL_ROUTE_POINTS = [
  [36.244498, 117.287531],
  [36.244512, 117.287902],
  [36.24452, 117.288318],
  [36.244498, 117.288796],
  [36.244255, 117.289248],
  [36.243846, 117.28964],
  [36.243343, 117.289987],
  [36.242787, 117.29033],
  [36.242214, 117.290618],
  [36.24176, 117.290874],
  [36.241457, 117.291047]
]
const TENCENT_MAP_DIRECTION_KEY = tencentMap.directionKey
const TENCENT_MAP_DIRECTION_MODES = ['driving', 'walking']

const TRIP_STATUS_CODE_IDLE = 'IDLE'
const TRIP_STATUS_CODE_RUNNING = 'RUNNING'
const TRIP_STATUS_CODE_STOPPED = 'STOPPED'

const TRIP_STATUS_IDLE = '未发车'
const TRIP_STATUS_RUNNING = '运行中'
const TRIP_STATUS_STOPPED = '已结束'

const MESSAGES = {
  loginExpired: '登录态失效，请重新登录',
  needLocationPermission: '需要定位权限',
  needLocationPermissionDesc: '司机端需要获取定位后才能上传车辆位置，请先开启定位权限。',
  goEnable: '去开启',
  cancel: '取消',
  openSettingFailed: '无法打开设置页',
  checkPermissionFailed: '定位权限检查失败',
  locationPermissionMissing: '未开启定位权限',
  enableGps: '请打开手机定位服务',
  startTrackingFailed: '开启持续定位失败',
  firstLocationFailed: '首次定位失败',
  tripStarted: '已发车',
  tripStartedCheckLocation: '已发车，请检查定位',
  tripStartFailed: '发车失败',
  tripStopped: '已结束发车',
  tripStopFailed: '结束发车失败',
  startTripFirst: '请先开始发车',
  locationFailed: '定位失败，请重试',
  testStopped: '测试已停止',
  testRoutePreparing: '测试路线准备中',
  planningRoute: '规划路线中',
  buildRouteFailed: '测试路线生成失败',
  reachedTarget: '已到达测试终点',
  testStartDefault: '测试已开始',
  testStartDriving: '驾车路线测试中',
  testStartWalking: '步行路线测试中',
  testStartManual: '预设路线测试中',
  testStartFallback: '直线回退测试中',
  uploadSuccess: '上报成功',
  uploadFailed: '位置上报失败'
}

const LABELS = {
  panelTitle: '司机面板',
  driver: '司机：',
  vehicle: '车辆：',
  route: '线路：',
  loginMode: '登录模式：',
  mockMode: 'Mock 模式',
  realLogin: '微信真实登录',
  status: '状态：',
  latitude: '纬度：',
  longitude: '经度：',
  speed: '速度：',
  startTrip: '开始发车',
  uploadOnce: '上传一次位置',
  startAutoUpload: '开启自动上传',
  stopAutoUpload: '停止自动上传',
  startTestRoute: '开始测试路线',
  stopTest: '停止测试',
  stopTrip: '结束发车',
  logout: '退出登录'
}

function createDashboardData() {
  return {
    driverName: '',
    vehicleId: '',
    routeId: '',
    routeName: '',
    tripStatusCode: TRIP_STATUS_CODE_IDLE,
    tripStatus: TRIP_STATUS_IDLE,
    latitude: '--',
    longitude: '--',
    speed: '--',
    autoUpload: false,
    mockMode: false,
    testing: false,
    showTestRoute: !!(features && features.enableTestRoute),
    labels: Object.assign({}, LABELS)
  }
}

module.exports = {
  UPLOAD_THROTTLE_MS,
  TEST_START_LATITUDE,
  TEST_START_LONGITUDE,
  TEST_TARGET_LATITUDE,
  TEST_TARGET_LONGITUDE,
  TEST_LOCATION_INTERVAL_MS,
  TEST_ROUTE_SAMPLE_DISTANCE_METERS,
  TEST_ROUTE_DEFAULT_SPEED,
  TEST_MANUAL_ROUTE_POINTS,
  TENCENT_MAP_DIRECTION_KEY,
  TENCENT_MAP_DIRECTION_MODES,
  TRIP_STATUS_CODE_IDLE,
  TRIP_STATUS_CODE_RUNNING,
  TRIP_STATUS_CODE_STOPPED,
  TRIP_STATUS_IDLE,
  TRIP_STATUS_RUNNING,
  TRIP_STATUS_STOPPED,
  MESSAGES,
  LABELS,
  createDashboardData
}
