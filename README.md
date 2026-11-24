# Shuttle 校园摆渡车通行

这是一个校园摆渡车定位项目，包含后端服务、司机端微信小程序、用户端微信小程序三部分。

## 项目结构

```text
.
├─ backend-springboot/   后端接口
├─ driver-miniapp/       司机端微信小程序
└─ user-miniapp/         用户端微信小程序
```

## 技术栈

- 后端：Spring Boot 3.3.2
- 数据库：MySQL 8
- 小程序：微信小程序原生开发
- 地图：腾讯地图

## 编码约定

- 仓库内文本文件统一使用 UTF-8 编码
- 建议在 Windows PowerShell 中查看中文文件时显式使用 `Get-Content -Encoding UTF8`

## 目录说明

### `backend-springboot`

后端负责账号绑定、登录态管理、线路查询、车辆实时状态、轨迹历史以及 WebSocket 推送。

### `driver-miniapp`

司机端小程序

- 位置权限检查与引导
- 前后台切换后恢复自动上报
- 按节流频率上传定位
- 微信手机号授权登录，按管理员预置手机号自动识别车辆和线路

配置文件：

- `driver-miniapp/config/index.js`：司机端接口地址与腾讯地图配置
- `driver-miniapp/config/local.example.js`：本地联调覆写示例，项目会在开发环境尝试加载同目录下的 `local.js`

### `user-miniapp`

用户端小程序

- WebSocket 断线重连
- 地图 Marker 聚合与动画
- 根据位置更新时间推导车辆速度

配置文件：

- `user-miniapp/config/index.js`：用户端接口地址与车辆实时推送地址
- `user-miniapp/config/local.example.js`：本地联调覆写示例，项目会在开发环境尝试加载同目录下的 `local.js`

## 本地启动

### 1. 准备环境

- JDK 17
- Maven 3.9+
- MySQL 8
- 微信开发者工具

### 2. 创建数据库

```sql
CREATE DATABASE shuttle_demo DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

### 3. 启动

![1775618663711](image/README/1775618663711.png)

## 本地联调提示

- 后端变量模板见 [`backend-springboot/.env.example`](backend-springboot/.env.example)
- 司机端和用户端在开发环境默认直连 `http://127.0.0.1:8080`；后端默认不会启用 Mock 登录，本地联调需显式设置 `WECHAT_MINIAPP_MOCK_LOGIN_ENABLED=true`
- 手机号登录还需要配置 `SHUTTLE_PHONE_HMAC_SECRET`；`dev` Profile 有仅用于演示数据的开发默认值，生产必须使用至少 32 位随机密钥
- 如果本地端口或域名不同，可以参考两个 `config/local.example.js` 调整覆写项
- 后端数据库由 Flyway 管理，启动前请确保账号具有建表和迁移权限

## 上线前检查

- 司机端和用户端必须使用两个独立的微信小程序 AppID；仓库当前的相同 AppID 仅用于现有 Demo 环境，不能作为两个独立小程序同时发布
- 为生产车辆生成独立高强度配对码，不要复用 README 中的演示码
- 配置真实微信密钥、HTTPS/WSS 合法域名，并确认腾讯地图 Key 已限制可调用来源和额度
- 司机端小程序必须是已完成认证的非个人主体，并在微信公众平台开通手机号快速验证额度、完成用户隐私保护指引
- 为所有启用司机预置唯一手机号摘要；正式版不得开启 Mock 登录或旧的车辆配对码登录接口
