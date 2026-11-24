ALTER TABLE driver_account
  ADD COLUMN phone_lookup_hash CHAR(64) NULL AFTER phone,
  ADD UNIQUE KEY uk_driver_phone_lookup_hash(phone_lookup_hash);
