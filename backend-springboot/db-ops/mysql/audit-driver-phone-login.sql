-- 只读审计脚本：在生产切换手机号登录前执行，任一结果非空都需要先处理。

-- 1. 启用司机必须已经配置手机号查询摘要。
SELECT vehicle_id, driver_name
FROM driver_account
WHERE enabled = 1
  AND (phone_lookup_hash IS NULL OR phone_lookup_hash = '');

-- 2. 已配置摘要必须是 64 位十六进制 HMAC-SHA256。
SELECT vehicle_id, driver_name
FROM driver_account
WHERE phone_lookup_hash IS NOT NULL
  AND phone_lookup_hash NOT REGEXP '^[0-9a-f]{64}$';

-- 3. 旧版明文手机号如果存在重复，需要在生成摘要前先确认账号归属。
SELECT phone, COUNT(*) AS account_count
FROM driver_account
WHERE phone IS NOT NULL AND phone <> ''
GROUP BY phone
HAVING COUNT(*) > 1;
