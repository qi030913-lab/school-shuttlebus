# 系统架构说明

## 总体说明

当前版本由 4 层组成：

1. 司机端微信小程序
2. 用户端微信小程序
3. Spring Boot 后端服务
4. MySQL 数据存储层

## 司机端调用链

司机打开小程序 -> 主动点击 `getPhoneNumber` 并同意授权 -> 同时调用 `wx.login` -> 请求 `/api/driver/phone-login` -> 后端分别换取 `openid` 和手机号 -> 对手机号生成 HMAC 查询摘要 -> 匹配管理员预置的 `driver_account` -> 自动确定车辆和线路 -> 生成 `driver_login_session` -> 返回 `loginToken` -> 司机端调用发车、收车、上传位置接口时带上 `X-Driver-Token`

## 用户端调用链

用户打开首页 -> 拉取线路信息 -> 调用 `/api/user/overview` 获取当前线路车辆视图 -> 接收 WebSocket 推送 -> 实时刷新地图与车辆列表

## 后端内部模块

### WechatAuthService

负责把小程序 `code` 换成 `openid`，也支持 mock 登录。

### WechatAccessTokenService / WechatPhoneNumberService

负责缓存微信稳定版 Access Token、消费一次性手机号动态凭证并校验手机号水印。真实手机号不会写入日志或返回客户端。

### DriverAccountService

负责按手机号摘要匹配预置司机，并校验司机与微信 `openid`、车辆、线路的绑定。

### DriverSessionService

负责生成和校验 `loginToken`。

### RouteService

负责线路读取。

### VehicleLocationService

负责：
- 车辆发车与收车状态
- 保存最新位置
- 写入历史轨迹

### DriverController

司机端接口入口，负责登录态校验和司机业务调用。

### UserController

用户端查询接口入口。

### VehicleWebSocketHandler

把车辆最新状态实时广播给用户端。
