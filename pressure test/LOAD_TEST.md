# 压测说明

这个目录现在有两套压测工具：

- [`k6-load-test.js`](./k6-load-test.js)：推荐日常使用。适合做稳定的 HTTP + WebSocket 混合压测、阈值校验、回归对比。
- [`load-test.js`](./load-test.js)：适合做本地深挖。它会自动拉起后端、回退到 MySQL 建会话，并能对账 `/api/diagnostics/websocket`。

当前这版项目的主要瓶颈不在“有没有 Redis”，而在两条同步链路：

1. `POST /api/driver/location` 写运行态和历史表
2. 坐标上报后向 `/ws/vehicles` 广播增量消息

## 推荐做法

优先用 `k6` 跑持续压测，再用 `load-test.js` 做本地定位。

- `k6` 更适合把压测配置写进脚本，并用阈值直接标记通过/失败。
- 当前仓库自带的 Node 脚本更适合回答“到底是服务端没发出去，还是压测机没收全”。

## 安装 k6

Windows 上可以直接按官方文档安装：

```powershell
winget install k6 --source winget
```

或者：

```powershell
choco install k6
```

本地验证：

```powershell
k6 version
```

## k6 脚本覆盖的场景

[`k6-load-test.js`](./k6-load-test.js) 默认包含三个场景：

- `overview_read`：持续请求 `GET /api/user/overview`
- `ws_subscribers`：先建立一批 `/ws/vehicles` 订阅连接
- `location_write`：在 WebSocket 连接建立后持续请求 `POST /api/driver/location`

默认阈值：

- 全局 `http_req_failed < 1%`
- `GET /api/user/overview` 的 `p95 < 500ms`
- `POST /api/driver/location` 的 `p95 < 300ms`
- WebSocket 连接成功率 `> 99%`

## k6 快速开始

### 1. 开发环境直接跑

先显式开启后端 Mock 登录并使用预置司机手机号。Mock 手机凭证只允许在开发环境使用。

```powershell
$env:BASE_URL="http://127.0.0.1:18080"
$env:VEHICLE_ID="BUS-01"
$env:MOCK_PHONE_CODE="mock-phone:13800000001"
k6 run ".\pressure test\k6-load-test.js"
```

默认预置数据里已经有：

- `BUS-01 -> R1`
- `BUS-02 -> R2`

### 2. 只压用户概览接口

```powershell
$env:OVERVIEW_RATE="30"
$env:OVERVIEW_DURATION_SEC="45"
$env:LOCATION_RATE="0"
$env:WS_SUBSCRIBERS="0"
k6 run ".\pressure test\k6-load-test.js"
```

### 3. 强化司机上报 + WebSocket

```powershell
$env:OVERVIEW_RATE="0"
$env:LOCATION_RATE="20"
$env:LOCATION_DURATION_SEC="60"
$env:WS_SUBSCRIBERS="100"
k6 run ".\pressure test\k6-load-test.js"
```

### 4. 非 mock 环境复用现成司机 token

如果目标环境关闭了 mock login，直接传 `DRIVER_TOKEN`：

```powershell
$env:BASE_URL="https://your-host"
$env:DRIVER_TOKEN="replace-with-driver-token"
$env:VEHICLE_ID="BUS-01"
k6 run ".\pressure test\k6-load-test.js"
```

## k6 常用环境变量

```text
BASE_URL                    后端地址，默认 http://127.0.0.1:18080
ROUTE_ID                    概览接口使用的线路，默认 R1
VEHICLE_ID                  压测司机绑定车辆，默认 BUS-01
DRIVER_TOKEN                可选，显式传入司机 token
MOCK_PHONE_CODE             开发手机号凭证，默认 mock-phone:13800000001
REQUEST_TIMEOUT             HTTP 超时，默认 10s

OVERVIEW_RATE               概览接口每秒迭代数，默认 20
OVERVIEW_DURATION_SEC       概览接口持续秒数，默认 30
OVERVIEW_PREALLOCATED_VUS   概览场景预分配 VU，默认 20
OVERVIEW_MAX_VUS            概览场景最大 VU，默认 60
OVERVIEW_P95_MS             概览阈值，默认 500

LOCATION_RATE               坐标上报每秒迭代数，默认 10
LOCATION_DURATION_SEC       坐标上报持续秒数，默认 30
LOCATION_PREALLOCATED_VUS   上报场景预分配 VU，默认 20
LOCATION_MAX_VUS            上报场景最大 VU，默认 80
LOCATION_P95_MS             上报阈值，默认 300

WS_SUBSCRIBERS              WebSocket 订阅连接数，默认 50
WS_WARMUP_SEC               先建立 WS 再开始上报的预热时间，默认 3
WS_DRAIN_SEC                上报完成后给 WS 留的排空时间，默认 5
WS_PING_INTERVAL_MS         WS ping 间隔，默认 15000

BASE_LATITUDE               位置上报起始纬度，默认 36.28
BASE_LONGITUDE              位置上报起始经度，默认 117.33
```

## 什么时候用旧的 Node 脚本

[`load-test.js`](./load-test.js) 依然很有用，尤其在这几种情况下：

- 你想让脚本自动 `mvn spring-boot:run`
- 你没有现成司机 token，还想在非 mock 登录失败后回退到 MySQL 建会话
- 你要读取 `vehicle_location_history` 的压测前后增量
- 你要对账 `/api/diagnostics/websocket`，分辨“服务端没发”还是“客户端没收全”

典型命令：

```powershell
node ".\pressure test\load-test.js" --base-url http://127.0.0.1:18080 --no-overview --location-requests 300 --location-concurrency 20 --ws-subscribers 50 --verbose
```

如果你怀疑 WebSocket 收包率异常，优先用这套脚本，因为它会把下面这些数据一起打出来：

- `websocketMessagesReceived`
- `expectedBroadcastMessages`
- `serverBroadcastDelivered`
- `diagnosticsDelta`

## 推荐压测流程

### 1. 先探活

```powershell
$env:OVERVIEW_RATE="5"
$env:OVERVIEW_DURATION_SEC="10"
$env:LOCATION_RATE="0"
$env:WS_SUBSCRIBERS="0"
k6 run ".\pressure test\k6-load-test.js"
```

### 2. 再压司机写链路

```powershell
$env:OVERVIEW_RATE="0"
$env:LOCATION_RATE="15"
$env:LOCATION_DURATION_SEC="45"
$env:WS_SUBSCRIBERS="50"
k6 run ".\pressure test\k6-load-test.js"
```

### 3. 最后混合压

```powershell
$env:OVERVIEW_RATE="30"
$env:LOCATION_RATE="20"
$env:LOCATION_DURATION_SEC="60"
$env:WS_SUBSCRIBERS="100"
k6 run ".\pressure test\k6-load-test.js"
```

## 观测建议

如果要认真看瓶颈，建议把压测和观测一起做。

### 1. Spring Boot 指标

当前后端还没有接入 Actuator / Prometheus。下一步建议加：

- `spring-boot-starter-actuator`
- `micrometer-registry-prometheus`

然后暴露：

- `/actuator/prometheus`

这样可以把 JVM、Tomcat、HTTP、连接池指标直接喂给 Prometheus / Grafana。

### 2. MySQL 指标

压 `POST /api/driver/location` 时，重点盯：

- `vehicle_location_runtime` 的 upsert
- `vehicle_location_history` 的 insert

建议开启 Performance Schema，重点查 statement summary tables，观察哪些 SQL 累积耗时最高、执行次数最多。

## 当前判断

基于现有代码结构，最容易先打满的通常不是微信登录，而是：

1. MySQL 持续写入
2. WebSocket 广播 fan-out
3. 用户侧 `overview` 的重复查库

后续如果继续追求更高吞吐，再考虑：

1. 用 Redis 保存车辆最新运行态
2. 用消息队列或 Redis Stream 解耦历史轨迹落库
3. 给 `overview` 做短 TTL 缓存
4. 多实例部署时把 WebSocket 广播从单机内存扇出升级为跨实例分发
