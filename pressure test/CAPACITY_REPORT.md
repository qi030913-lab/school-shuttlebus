# Shuttle 本机混合压力测试报告

更新时间：2026-07-06 07:30 左右

## 结论

- 本机长时间稳定容量：800 个乘客并发用户，持续 10 分钟通过。
- 本机短时已通过容量：1000 个乘客并发用户，持续 180 秒通过。
- 1000 用户长测结论：未纳入稳定容量。一次 600 秒长测在约 566 次广播后出现约 2% `socket hang up`，当时脚本未设置 HTTP 请求超时；后端日志无异常栈，疑似本机压测进程/连接资源边界或长连接稳定性问题，需要单独隔离复测。
- 口径：1 个乘客 = 1 个 `/ws/vehicles` WebSocket 长连接 + 每 10 秒 1 次 `GET /api/user/overview`；司机固定 2 台车，每台 1 QPS `POST /api/driver/location`。

## 判定标准

- HTTP 错误率 `< 1%`
- 关键接口 p95 `< 500ms`
- WebSocket 握手成功率 `> 99%`
- 推送接收率 `>= 95%`
- DB history 增量应接近 `司机数 * 位置上报频率 * 秒数`

## 已实施优化

- WebSocket 广播从请求线程同步逐连接发送，改为有界异步广播池。
- 进一步把广播入口改为“广播批次入队 + 后台 fan-out + 单连接发送任务”，降低 `POST /api/driver/location` 被乘客连接数线性拖慢的风险。
- WebSocket 诊断增加 fan-out submitted/completed/rejected、队列、线程池任务等指标。
- `GET /api/user/overview` 增加 1 秒路线级缓存，并对同一路线缓存 miss 做互斥，避免高并发同一秒缓存穿透。
- 司机发车/收车后按 route 失效 overview 缓存；位置上报不再每秒强制失效。
- 位置上报链路保留 runtime upsert + history insert，状态校验改为轻量 `findStatusByVehicleId`。
- WebSocket 推送消息体从 HTTP `ApiResponse` 外壳改为直接事件体 `{ type, vehicle }`，小程序兼容直接事件与旧包装格式。
- 压测脚本增强 capacity 模式、动态等待广播队列排空、等待客户端 WebSocket 消息回调、增加 HTTP request timeout。

## 核心结果

| 乘客并发 | 时长 | overview RPS | location RPS | HTTP 错误率 | overview p95 | location p95 | WS 连接 | WS 接收率 | history 增量 | 结果 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 450 | 180s | 45 | 2 | 0% | 12.88ms | 34.11ms | 450/450 | 100% | 360 | 通过 |
| 500 | 180s | 50 | 2 | 0% | 51.66ms | 31.05ms | 500/500 | 100% | 360 | 通过 |
| 800 | 180s | 80 | 2 | 0% | 189.84ms | 120.39ms | 800/800 | 100% | 360 | 通过 |
| 1000 | 180s | 100 | 2 | 0% | 120.34ms | 31.64ms | 1000/1000 | 100% | 360 | 通过 |
| 800 | 300s | 80 | 2 | 0% | 75.80ms | 17.73ms | 800/800 | 100% | 600 | 通过 |
| 800 | 600s | 80 | 2 | 0% | 75.67ms | 17.44ms | 800/800 | 100% | 1200 | 通过 |
| 1000 | 600s | 约 100 | 2 | 约 2% | 110.68ms* | 32.69ms* | 1000/1000 | 100% | 564 | 未通过 |

`*` 1000 用户 600s 那轮出现 `socket hang up`，且当时脚本未设置 HTTP 请求超时，p95 可参考但不作为稳定结论。

## 800 用户 10 分钟稳定性明细

- HTTP completed：49,200
- HTTP failures：0
- HTTP error rate：0%
- overview：48,000 成功，p50 2.50ms，p95 75.67ms，p99 138.09ms
- location：1,200 成功，p50 12.83ms，p95 17.44ms，p99 27.31ms
- WebSocket：800/800 建连成功，0 close，0 error
- 推送：服务端 delivered 961,600，客户端收到 961,600，接收率 100%
- DB history：增量 1,200，与 `2 QPS * 600s` 一致
- Tomcat：当前连接约 809，未触达 `maxConnections=4096`
- 广播池：0 rejected，队列最终为 0，fan-out submitted/completed 均为 1202

## 验证命令

```powershell
mvn test
node --check ".\pressure test\load-test.js"
$env:LOAD_TEST_MYSQL_PASSWORD="从安全的本地环境变量读取"
node ".\pressure test\load-test.js" --mode capacity --start-backend --backend-port 18080 --mysql-password $env:LOAD_TEST_MYSQL_PASSWORD --passenger-users 800 --duration-sec 600 --driver-count 2 --driver-location-rate 1 --request-timeout-ms 10000 --verbose
```

当前完整回归：`mvn test` 通过，105 tests / 0 failures / 0 errors；司机端与用户端另有 7 个 Node 回归测试通过。

## 建议

- 当前本机可报告为：800 乘客并发长时间稳定，1000 乘客并发短时可通过。
- 如果要把稳定容量继续提升到 1000+，建议下一轮用独立压测机或至少把压测客户端与后端拆进两个进程/机器，排除“同机 1000 WebSocket 客户端”对后端指标的干扰。
- 生产容量不能直接等同本机数字，应在目标服务器、目标数据库、目标网络下复跑同一脚本。
