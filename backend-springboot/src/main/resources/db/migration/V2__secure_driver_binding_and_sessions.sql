ALTER TABLE driver_account
  MODIFY COLUMN open_id VARCHAR(64) NULL,
  ADD COLUMN pairing_code_hash CHAR(64) NULL AFTER enabled;

ALTER TABLE driver_login_session
  ADD COLUMN login_token_hash CHAR(64) NULL AFTER login_token;

UPDATE driver_login_session
SET login_token_hash = SHA2(login_token, 256)
WHERE login_token_hash IS NULL;

ALTER TABLE driver_login_session
  MODIFY COLUMN login_token_hash CHAR(64) NOT NULL,
  DROP INDEX uk_login_token,
  DROP COLUMN login_token,
  ADD UNIQUE KEY uk_login_token_hash(login_token_hash);
