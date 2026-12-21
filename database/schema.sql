-- FandIt v0.1
-- Run once in an EMPTY development schema.
-- UTF-8, InnoDB on MySQL.

CREATE TABLE app_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  nickname VARCHAR(40) NOT NULL,
  password_hash VARCHAR(255),
  role_code VARCHAR(16) NOT NULL DEFAULT 'USER',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE category (
  id INT PRIMARY KEY,
  name VARCHAR(32) UNIQUE NOT NULL
);

CREATE TABLE location (
  id INT PRIMARY KEY,
  name VARCHAR(48) UNIQUE NOT NULL
);

CREATE TABLE item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  owner_id BIGINT NOT NULL,
  kind VARCHAR(8) NOT NULL
    CHECK (kind IN ('LOST','FOUND')),
  title VARCHAR(60) NOT NULL,
  category_id INT NOT NULL,
  location_id INT NOT NULL,
  color VARCHAR(20) NOT NULL,
  description VARCHAR(300) NOT NULL,
  event_date DATE NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'OPEN'
    CHECK (status IN ('OPEN','PENDING','APPROVED','RETURNED')),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (owner_id) REFERENCES app_user(id),
  FOREIGN KEY (category_id) REFERENCES category(id),
  FOREIGN KEY (location_id) REFERENCES location(id)
);

CREATE INDEX idx_item_candidates
  ON item(kind, status, category_id, event_date);

-- 图片表：
-- item_id IS NULL：临时图片。
-- item_id IS NOT NULL：已绑定正式物品。
-- 临时图片默认 24 小时后过期。
-- 一个物品最多绑定一张图片。

CREATE TABLE item_image (
  id VARCHAR(36) PRIMARY KEY,
  owner_id BIGINT NOT NULL,
  item_id BIGINT NULL,
  storage_key VARCHAR(255) NOT NULL UNIQUE,
  media_type VARCHAR(40) NOT NULL DEFAULT 'image/jpeg',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at TIMESTAMP NULL,
  FOREIGN KEY (owner_id) REFERENCES app_user(id),
  FOREIGN KEY (item_id) REFERENCES item(id),
  UNIQUE (item_id)
);

CREATE INDEX idx_item_image_expiry
  ON item_image(item_id, expires_at);

CREATE TABLE claim (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_id BIGINT NOT NULL,
  applicant_id BIGINT NOT NULL,
  proof VARCHAR(300) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (item_id) REFERENCES item(id),
  FOREIGN KEY (applicant_id) REFERENCES app_user(id)
);

CREATE INDEX idx_claim_history
  ON claim(item_id, id);

CREATE TABLE ai_feature (
  item_id BIGINT PRIMARY KEY,
  features TEXT NOT NULL,
  model_name VARCHAR(80) NOT NULL,
  FOREIGN KEY (item_id) REFERENCES item(id)
);

CREATE TABLE match_record (
  lost_id BIGINT NOT NULL,
  found_id BIGINT NOT NULL,
  score INT NOT NULL CHECK (score BETWEEN 0 AND 100),
  reasons VARCHAR(300) NOT NULL,
  PRIMARY KEY (lost_id, found_id),
  FOREIGN KEY (lost_id) REFERENCES item(id),
  FOREIGN KEY (found_id) REFERENCES item(id)
);

CREATE TABLE message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  recipient_id BIGINT NOT NULL,
  item_id BIGINT,
  body VARCHAR(300) NOT NULL,
  read_at TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (recipient_id) REFERENCES app_user(id),
  FOREIGN KEY (item_id) REFERENCES item(id)
);

CREATE TABLE operation_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  actor_id BIGINT NOT NULL,
  action_code VARCHAR(40) NOT NULL,
  target_id BIGINT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (actor_id) REFERENCES app_user(id)
);