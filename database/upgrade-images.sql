-- MySQL 8, after upgrade-auth.sql. Back up first. v0.1 reserved item_image must be EMPTY.
-- This migration keeps the original table and never removes files.
ALTER TABLE item_image
  MODIFY item_id BIGINT NULL,
  ADD UNIQUE (item_id),
  MODIFY storage_key CHAR(36) NOT NULL,
  ADD UNIQUE (storage_key),
  ADD COLUMN uploader_id BIGINT NOT NULL,
  ADD COLUMN uploaded_at BIGINT NOT NULL,
  ADD FOREIGN KEY (uploader_id) REFERENCES app_user(id);
CREATE INDEX idx_image_expiry ON item_image(item_id, uploaded_at);
