# 数据库脚本迁移说明

本目录不再维护可直接执行的 schema/data 副本。数据库结构由 Flyway 管理：

- `src/main/resources/db/migration/V1__initial_schema.sql`
- `src/main/resources/db/migration/V2__secure_driver_binding_and_sessions.sql`
- `src/main/resources/db/migration/V3__driver_phone_login.sql`
- `src/main/resources/db/dev/R__demo_data.sql`

请通过应用启动执行迁移；生产环境不会自动加载开发演示数据。

生产切换手机号登录前，还必须执行只读审计脚本 `audit-driver-phone-login.sql`。缺失摘要、非法摘要或重复旧手机号的查询结果必须全部为空。
