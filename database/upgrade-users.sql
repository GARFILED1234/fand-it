-- Existing MySQL 8 development database only. Back up first and run once after A-02/A-03.
ALTER TABLE app_user ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE operation_log ADD COLUMN reason VARCHAR(200);
CREATE INDEX idx_operation_target ON operation_log(target_id, id);
