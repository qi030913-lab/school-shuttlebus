# backend-springboot

## 运行前准备

1. 创建 MySQL 数据库：

```sql
CREATE DATABASE shuttle_demo DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

2. 通过环境变量配置数据库连接，常用项如下：

```powershell
$env:SPRING_DATASOURCE_URL="jdbc:mysql://127.0.0.1:3306/shuttle_demo?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:SPRING_DATASOURCE_USERNAME="root"
$env:SPRING_DATASOURCE_PASSWORD="你的数据库密码"
```

3. 如果你要接真实微信小程序登录，配置下面两个环境变量：

```powershell
$env:WECHAT_MINIAPP_APP_ID="你的小程序 appid"
$env:WECHAT_MINIAPP_SECRET="你的小程序 secret"
$env:SHUTTLE_PHONE_HMAC_SECRET="至少32位的随机密钥"
```

如果你只是本地联调，需要显式开启：

```powershell
$env:WECHAT_MINIAPP_MOCK_LOGIN_ENABLED="true"
```

这样后端会跳过真实的 `jscode2session` 和手机号接口，使用 `mock-phone:手机号` 形式的开发凭证。生产环境必须保持 `false`。

## 启动

```bash
mvn spring-boot:run
```

如果你习惯先整理一份变量清单，可以参考 [`.env.example`](.env.example)。

## Profiles

- No profile is activated by default; secure defaults are used
- Run development explicitly in PowerShell: `mvn spring-boot:run "-Dspring-boot.run.profiles=dev"`
- Run production explicitly in PowerShell: `mvn spring-boot:run "-Dspring-boot.run.profiles=prod"`
- Flyway manages schema migrations; the `dev` profile additionally loads repeatable demo data
- Production requires `WECHAT_MINIAPP_APP_ID` and `WECHAT_MINIAPP_SECRET`
- `prod` Profile 会在启动时强制拒绝 Mock 登录、缺失微信密钥或少于 32 位的手机号 HMAC 密钥；旧登录兼容开关仍默认为关闭

## 当前核心接口

- `POST /api/driver/phone-login` 司机微信手机号授权登录
- `POST /api/driver/wx-login` 旧车辆配对码登录；仅在显式开启兼容开关时可用
- `GET /api/driver/me` 获取当前司机信息
- `POST /api/driver/start` 发车
- `POST /api/driver/stop` 收车
- `POST /api/driver/location` 上传位置
- `POST /api/driver/logout` 注销当前司机登录态
- `GET /api/common/routes` 查询线路
- `GET /api/user/overview?routeId=R1` 用户端查看线路总览

## 司机端鉴权说明

司机端点击微信原生 `getPhoneNumber` 按钮后，提交 `wx.login` 返回的 `loginCode` 和手机号授权返回的 `phoneCode`。后端只信任微信服务端换取的手机号，通过 HMAC 摘要匹配预置司机，自动确定车辆和线路，并返回 `loginToken`。手机号、`openid` 和手机号摘要不会出现在 API 响应中。

初始演示数据里预置了：

- `BUS-01` / `张师傅` / `R1`
- `BUS-02` / `李师傅` / `R2`

开发手机号（仅在显式启用 Mock 登录时使用）：

- `BUS-01`: `mock-phone:13800000001`
- `BUS-02`: `mock-phone:13800000002`

旧流程演示配对码（仅用于兼容测试，默认接口关闭）：

- `BUS-01`: `BUS01-PAIR-2026`
- `BUS-02`: `BUS02-PAIR-2026`

司机登录成功后，后端会返回 `loginToken`。
之后司机端调用 `/api/driver/me`、`/api/driver/start`、`/api/driver/stop`、`/api/driver/location` 时，需要在请求头里带：

```http
X-Driver-Token: 返回的loginToken
```

## 调试接口

- `GET /api/diagnostics/websocket` 只在开发环境开放
- 开发环境也必须设置 `SHUTTLE_DEBUG_ENDPOINTS_ENABLED=true` 才会开放诊断端点
- 如果配置了 `SHUTTLE_DEBUG_ACCESS_TOKEN`，请求时需要带 `debugToken` 查询参数
- 诊断快照的 `driverLogin` 节点包含手机号登录、微信手机号接口和 Access Token 刷新聚合计数，不记录手机号、OpenID 或动态凭证；微信后台账单仍是实际计费的权威来源

## 数据库迁移

数据库结构和演示数据由 `src/main/resources/db/migration`、`src/main/resources/db/dev` 中的 Flyway 脚本管理，不要再手工执行建表脚本；已有数据库启动时会自动基线并执行后续迁移。生产切换手机号登录前，手动执行只读体检脚本 [`db-ops/mysql/audit-driver-phone-login.sql`](db-ops/mysql/audit-driver-phone-login.sql)。

V3 新增 `phone_lookup_hash` 唯一字段。生产环境上线前先为所有启用司机生成手机号 HMAC 摘要，数据库只保留掩码手机号用于人工核对。摘要的规范化输入为 `国家码:纯手机号`，例如 `86:13800000001`。

`SHUTTLE_PHONE_HMAC_SECRET` 必须稳定保管；直接更换会导致已有手机号摘要无法匹配。需要轮换时应先用新密钥批量重算全部司机摘要，再切换应用配置。

可以在不把 HMAC 密钥写进命令参数的情况下生成摘要：

```powershell
$env:SHUTTLE_PHONE_HMAC_SECRET="至少32位的生产随机密钥"
node -e "const c=require('crypto');const [cc,p]=process.argv.slice(1);console.log(c.createHmac('sha256',process.env.SHUTTLE_PHONE_HMAC_SECRET).update(cc.replace(/\\D/g,'')+':'+p.replace(/\\D/g,'')).digest('hex'))" -- 86 13800000001
```

上线前检查缺失数据：

```sql
SELECT vehicle_id, driver_name
FROM driver_account
WHERE enabled = 1 AND phone_lookup_hash IS NULL;
```

结果必须为空。然后通过受控管理流程写入掩码和摘要：

```sql
UPDATE driver_account
SET phone = '138****0001', phone_lookup_hash = '上一步生成的64位摘要'
WHERE vehicle_id = 'BUS-01';
```

生产环境如需临时兼容旧客户端，必须显式设置 `SHUTTLE_LEGACY_DRIVER_LOGIN_ENABLED=true`，完成升级后立即关闭。旧流程新增未绑定车辆时，仍必须生成高强度随机配对码并只保存摘要：

```sql
UPDATE driver_account
SET pairing_code_hash = SHA2('线下发放的随机配对码', 256)
WHERE vehicle_id = 'BUS-01' AND open_id IS NULL;
```
