# 接口清单

## 1. 公共接口

### GET /api/common/routes

查询全部线路信息。

## 2. 司机端接口

### POST /api/driver/phone-login

司机主动同意微信手机号授权后，提交两个不同用途的一次性凭证。后端用手机号匹配预置司机账号，客户端不能指定车辆。

请求体：

```json
{
  "loginCode": "wx.login返回的code",
  "phoneCode": "getPhoneNumber返回的动态code"
}
```

### POST /api/driver/wx-login

旧车辆配对码登录接口。默认隐藏，仅在显式启用 `SHUTTLE_LEGACY_DRIVER_LOGIN_ENABLED` 时用于过渡或本地兼容。

### GET /api/driver/me

读取当前登录司机信息。

### POST /api/driver/logout

删除当前登录态。请求头仍需携带 `X-Driver-Token`。

### POST /api/driver/start

司机发车。

### POST /api/driver/stop

司机收车。

### POST /api/driver/location

上传车辆实时位置。

请求体：

```json
{
  "latitude": 39.9091,
  "longitude": 116.3972,
  "speed": 8.6
}
```

## 3. 用户端接口

用户端接口保持匿名访问，不要求司机 Token 或微信登录。

### GET /api/user/vehicles?routeId=R1

查看某条线路当前车辆。

### GET /api/user/vehicles/{vehicleId}

查看单车详情。

### GET /api/user/overview?routeId=R1

返回某条线路的线路信息与车辆实时视图。

## 4. WebSocket

### wss://gps.hiwcq.com/ws/vehicles

后端广播全部车辆最新状态给用户端。
