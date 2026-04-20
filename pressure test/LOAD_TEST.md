# 压测脚本说明

仓库根目录提供了可复用的压测脚本 [`load-test.js`](./load-test.js)，用于验证后端两条核心链路：

- `GET /api/user/overview` 概览查询
- `POST /api/driver/location` 司机实时坐标上报

脚本也支持在压测坐标上报时同时拉起一批 WebSocket 订阅连接，用来观察广播稳定性和吞吐。

## 先说结论

- 当前项目代码里没有接入 Redis。
- 这一版项目的主要瓶颈并不是“没上 Redis”，而是坐标上报后的同步数据库写入和广播链路。
- 现阶段已经把“每次上报都全量广播车辆列表”改成了“按车辆增量广播”，并补了 WebSocket 并发发送保护。
- 本地压测时请优先使用 `18080` 端口，当前环境里的 `8080` 被其他服务占用了，压测结果会串台。

## 环境要求

- Node.js
- Maven
- MySQL 8
- 已初始化好的 `shuttle_demo` 数据库

额外说明：

- 脚本默认读取 [`backend-springboot/src/main/resources/application.yml`](./backend-springboot/src/main/resources/application.yml) 里的数据库连接。
- 如果你的本地数据库连接不同，可以用命令行参数覆盖。
- 脚本使用当前 Node 运行时提供的 `WebSocket`；如果运行时报 `Global WebSocket is not available`，说明 Node 版本偏老，需要升级运行时。

## 快速开始

### 1. 仅压测概览接口

这个模式不依赖司机登录态，适合先确认服务是否可用。

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080 --no-location
```

### 2. 压测实时坐标上报 + WebSocket

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080
```

默认参数：

- `overviewRequests=400`
- `overviewConcurrency=40`
- `locationRequests=300`
- `locationConcurrency=20`
- `wsSubscribers=50`

### 3. 仅压测实时坐标上报

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080 --no-overview --location-requests 500 --ws-subscribers 100
```

### 4. 由脚本自动启动后端

脚本会在 `backend-springboot` 目录执行 `mvn spring-boot:run`，并附带：

- `-Dserver.port=18080`
- `-Dwechat.miniapp.mock-login-enabled=true`

命令示例：

```powershell
node .\load-test.js --start-backend --backend-port 18080
```

## 登录态获取逻辑

在压测 `POST /api/driver/location` 时，脚本需要司机端 `X-Driver-Token`。处理顺序如下：

1. 先尝试调用 `/api/driver/wx-login`
2. 如果登录不可用，再回退到 MySQL 里直接创建压测司机会话
3. 如果你已经有现成 token，也可以手工传入，完全跳过自动登录

示例：

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080 --driver-token your-token
```

## 常用参数

```text
--base-url <url>               后端地址，默认 http://127.0.0.1:18080
--start-backend                压测前自动启动后端
--backend-port <port>          自动启动后端时使用的端口
--wait-timeout-sec <sec>       等待后端启动超时，默认 120 秒
--driver-token <token>         显式传入司机 token
--route-id <routeId>           压测使用的线路 ID，默认 R1
--vehicle-id <vehicleId>       压测使用的车辆 ID
--driver-name <name>           压测使用的司机名
--overview-requests <count>    概览接口总请求数
--overview-concurrency <count> 概览接口并发数
--location-requests <count>    坐标上报总请求数
--location-concurrency <count> 坐标上报并发数
--ws-subscribers <count>       WebSocket 订阅连接数
--no-overview                  跳过概览接口压测
--no-location                  跳过坐标上报压测
--mysql-host <host>            覆盖 MySQL host
--mysql-port <port>            覆盖 MySQL port
--mysql-user <user>            覆盖 MySQL 用户名
--mysql-password <password>    覆盖 MySQL 密码
--mysql-database <database>    覆盖 MySQL 库名
--verbose                      输出阶段日志
```

## 输出说明

脚本最终会输出一段 JSON，重点字段如下：

- `baseUrl`：压测目标地址
- `tokenSource`：司机 token 来源，可能是 `http-login`、`mysql-session`、`provided-token`
- `tokenFallbackNote`：HTTP 登录失败时的原因
- `historyCountBefore` / `historyCountAfter`：压测前后的 `vehicle_location_history` 行数
- `historyCountDelta`：本次压测新增的历史坐标条数
- `results`：每个场景的结果数组

单个场景里常看这些字段：

- `ok` / `fail`：成功与失败请求数
- `avgMs`：平均耗时
- `p50Ms` / `p95Ms` / `p99Ms`：分位耗时
- `rps`：吞吐
- `groupedFailures`：按错误原因聚合后的失败统计
- `websocketSubscribers`：已建立的 WebSocket 订阅数
- `websocketMessagesReceived`：压测期间收到的 WebSocket 消息数
- `websocketCloseEvents` / `websocketErrorEvents`：压测期间客户端侧的关闭与错误事件数
- `expectedBroadcastMessages`：按 `成功上报数 * WebSocket 订阅数` 计算出的理论广播条数
- `serverBroadcastDelivered`：服务端诊断口统计到的实际广播发送条数
- `clientReceiveRate`：客户端实际收到消息 / 理论广播数
- `serverDeliverRate`：服务端实际发送消息 / 理论广播数
- `diagnosticsBefore` / `diagnosticsAfter` / `diagnosticsDelta`：服务端诊断口的前后快照与差值

## 对账模式

如果你怀疑 `websocketMessagesReceived` 偏低，不要直接下结论说后端丢消息了。现在脚本会优先访问：

- `/api/diagnostics/websocket`

然后同时给出：

- 客户端收到多少
- 服务端实际发了多少
- 两边差了多少

推荐命令：

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080 --no-overview --location-requests 300 --location-concurrency 10 --ws-subscribers 1000 --ws-drain-wait-ms 3000 --verbose
```

如果客户端统计偏低，但 `serverBroadcastDelivered` 接近 `expectedBroadcastMessages`，说明更可能是压测机本身的 Node 事件循环、消息回调处理或收尾等待时间不够，而不是服务端广播失败。

## 推荐压测流程

### 基础可用性检查

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080 --no-location --overview-requests 20 --overview-concurrency 2 --verbose
```

### 坐标链路稳定性验证

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080 --no-overview --location-requests 300 --location-concurrency 20 --ws-subscribers 50 --verbose
```

### 提高 WebSocket 压力

```powershell
node .\load-test.js --base-url http://127.0.0.1:18080 --no-overview --location-requests 500 --location-concurrency 30 --ws-subscribers 100 --verbose
```

## 已验证过的一组有效结果

以下数据来自本项目在 `18080` 端口的有效本地压测，场景为：

- `wsSubscribers=50`
- `locationRequests=300`
- `locationConcurrency=20`

结果：

- `ok=300`
- `fail=0`
- `avgMs=76.44`
- `p50Ms=66.16`
- `p95Ms=151.18`
- `p99Ms=167.32`
- `rps=257.8`
- `websocketMessagesReceived=15000`

这组结果的重点是：并发广播异常已经修掉，稳定性恢复，但吞吐和延迟仍有继续优化空间。

## 后续优化建议

如果后面我们继续追求更高吞吐，再考虑 Redis 会更有价值，优先方向建议是：

1. 用 Redis 保存车辆最新坐标，减少“每次上报都查/写关系型库”的热点竞争
2. 用 Redis Pub/Sub 或 Stream 做多实例下的广播解耦
3. 把历史轨迹写入改成异步落库或批量写入
4. 对用户端概览接口增加短期缓存，避免高频重复查库

换句话说，Redis 更适合做下一阶段扩展，而不是当前性能问题的第一刀。
