# 数据库设计

## route_info

线路主表。

关键字段：
- route_id
- route_name
- service_time

## driver_account

司机账号绑定表。

关键字段：
- open_id
- driver_name
- phone（仅保存掩码展示值）
- phone_lookup_hash（使用服务端密钥生成的 HMAC-SHA256 查询摘要）
- vehicle_id
- route_id
- enabled
- pairing_code_hash（首次绑定时校验，绑定成功后清空）

约束：
- `open_id` 唯一
- `phone_lookup_hash` 唯一；允许未启用或待补录账号暂时为空
- `vehicle_id` 唯一

## driver_login_session

司机登录态表。

关键字段：
- login_token_hash（只保存登录令牌摘要）
- open_id
- vehicle_id
- expire_at

约束：
- `login_token_hash` 唯一
- `open_id` 唯一

## vehicle_runtime

车辆实时状态表。

关键字段：
- vehicle_id
- route_id
- driver_name
- latitude
- longitude
- speed
- status
- updated_at

## vehicle_location_history

历史轨迹表。

关键字段：
- vehicle_id
- route_id
- latitude
- longitude
- speed
- report_time
