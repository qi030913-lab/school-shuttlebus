INSERT INTO route_info(route_id, route_name, service_time) VALUES
('R1', '东门环线', '07:00-22:00'),
('R2', '南门快线', '07:30-21:30')
ON DUPLICATE KEY UPDATE
route_name = VALUES(route_name),
service_time = VALUES(service_time);

INSERT INTO driver_account(
  open_id, driver_name, phone, phone_lookup_hash, vehicle_id, route_id, enabled, pairing_code_hash
) VALUES
(NULL, '张师傅', '138****0001', 'e915e38f45cca4db59ad815c2039ddc81537c7819d67b9fd8b6954f3057092db', 'BUS-01', 'R1', 1, '9157a26d78ddfa4e01d61409b97143280af9ac5026987ae901b971c1384dd188'),
(NULL, '李师傅', '138****0002', '9a87d82767be73390c6b872ee9b608e47c21409eb11fe502c9a42c76c4445bd1', 'BUS-02', 'R2', 1, '467bf3bb79245522ba850ed77dd83e1c2562d58b9261029046b2efe1ac1c56aa')
ON DUPLICATE KEY UPDATE
driver_name = VALUES(driver_name),
route_id = VALUES(route_id),
enabled = VALUES(enabled),
phone = VALUES(phone),
phone_lookup_hash = VALUES(phone_lookup_hash),
pairing_code_hash = CASE
  WHEN driver_account.open_id IS NULL THEN COALESCE(driver_account.pairing_code_hash, VALUES(pairing_code_hash))
  ELSE driver_account.pairing_code_hash
END;
