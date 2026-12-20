-- FandIt v0.1. Run once in an EMPTY development schema, UTF-8, InnoDB on MySQL.
CREATE TABLE app_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(32) UNIQUE,
  nickname VARCHAR(40) NOT NULL,
  password_hash VARCHAR(255),
  role_code VARCHAR(16) NOT NULL DEFAULT 'USER',
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE auth_session (
  token_id CHAR(36) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  expires_at BIGINT NOT NULL,
  FOREIGN KEY (user_id) REFERENCES app_user(id)
);
CREATE INDEX idx_auth_expiry ON auth_session(expires_at);
CREATE TABLE category (id INT PRIMARY KEY, name VARCHAR(32) UNIQUE NOT NULL);
CREATE TABLE location (id INT PRIMARY KEY, name VARCHAR(48) UNIQUE NOT NULL);

CREATE TABLE item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  owner_id BIGINT NOT NULL,
  kind VARCHAR(8) NOT NULL CHECK (kind IN ('LOST','FOUND')),
  title VARCHAR(60) NOT NULL,
  category_id INT NOT NULL,
  location_id INT NOT NULL,
  color VARCHAR(20) NOT NULL,
  description VARCHAR(300) NOT NULL,
  event_date DATE NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'OPEN' CONSTRAINT chk_item_status CHECK (status IN ('OPEN','PENDING','APPROVED','RETURNED','HIDDEN')),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (owner_id) REFERENCES app_user(id),
  FOREIGN KEY (category_id) REFERENCES category(id),
  FOREIGN KEY (location_id) REFERENCES location(id)
);
CREATE INDEX idx_item_list ON item(kind, category_id, id);
CREATE INDEX idx_item_candidates ON item(kind, status, category_id, event_date);
CREATE TABLE item_image (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_id BIGINT UNIQUE,
  uploader_id BIGINT NOT NULL,
  storage_key CHAR(36) NOT NULL UNIQUE,
  uploaded_at BIGINT NOT NULL,
  FOREIGN KEY (uploader_id) REFERENCES app_user(id),
  FOREIGN KEY (item_id) REFERENCES item(id)
);
CREATE INDEX idx_image_expiry ON item_image(item_id, uploaded_at);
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
CREATE INDEX idx_claim_applicant ON claim(applicant_id, id);
CREATE INDEX idx_claim_history ON claim(item_id, id);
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
  reason VARCHAR(200),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (actor_id) REFERENCES app_user(id)
);
CREATE INDEX idx_operation_target ON operation_log(target_id, id);
