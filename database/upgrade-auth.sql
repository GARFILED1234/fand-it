-- Existing v0.1 MySQL database only. Back up and run once before starting the new backend.
ALTER TABLE app_user ADD COLUMN username VARCHAR(32) UNIQUE;
CREATE TABLE auth_session (
  token_id CHAR(36) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  expires_at BIGINT NOT NULL,
  FOREIGN KEY (user_id) REFERENCES app_user(id)
);
CREATE INDEX idx_auth_expiry ON auth_session(expires_at);
