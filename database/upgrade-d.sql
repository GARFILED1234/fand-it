-- MySQL 8.0.16+ only. Back up the selected A-04 database first.
-- The original inline CHECK has a generated name. Resolve it in the current schema.
SET @old_status = (
    SELECT tc.CONSTRAINT_NAME
    FROM information_schema.TABLE_CONSTRAINTS tc
    JOIN information_schema.CHECK_CONSTRAINTS cc
      ON cc.CONSTRAINT_SCHEMA=tc.CONSTRAINT_SCHEMA AND cc.CONSTRAINT_NAME=tc.CONSTRAINT_NAME
    WHERE tc.TABLE_SCHEMA=DATABASE() AND tc.TABLE_NAME='item'
      AND tc.CONSTRAINT_TYPE='CHECK' AND LOWER(cc.CHECK_CLAUSE) LIKE '%status%'
);
SET @change_status = IF(@old_status = 'chk_item_status_d', 'SELECT 1', CONCAT('ALTER TABLE item ',
    IF(@old_status IS NULL, '', CONCAT('DROP CHECK `', REPLACE(@old_status,'`','``'), '`, ')),
    'ADD CONSTRAINT chk_item_status_d CHECK (status IN (''OPEN'',''PENDING'',''APPROVED'',''RETURNED'',''HIDDEN''))'));
PREPARE d_stmt FROM @change_status;
EXECUTE d_stmt;
DEALLOCATE PREPARE d_stmt;

-- D1 index from f45021c. Some databases already installed it separately.
SET @add_list = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='item' AND INDEX_NAME='idx_item_list'),
    'SELECT 1','CREATE INDEX idx_item_list ON item(kind,category_id,id)');
PREPARE d_stmt FROM @add_list;
EXECUTE d_stmt;
DEALLOCATE PREPARE d_stmt;
SET @add_claim = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='claim' AND INDEX_NAME='idx_claim_applicant'),
    'SELECT 1','CREATE INDEX idx_claim_applicant ON claim(applicant_id,id)');
PREPARE d_stmt FROM @add_claim;
EXECUTE d_stmt;
DEALLOCATE PREPARE d_stmt;

-- Expect zero rows. The existing match_record primary key already deduplicates pairs.
SELECT item_id, COUNT(*) AS active_count FROM claim
WHERE status IN ('PENDING','APPROVED') GROUP BY item_id HAVING COUNT(*) > 1;
