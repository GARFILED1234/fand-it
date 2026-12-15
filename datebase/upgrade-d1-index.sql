-- D1 可选索引：分页检索按 kind/category 过滤、按 id 倒序
-- 课程数据量下不加也够用；接 MySQL 实机验收（T11）前建议加上，避免全表扫描。
-- 执行一次即可，重复执行会报 duplicate key name，忽略即可。
USE fandit_dev;

CREATE INDEX idx_item_list ON item(kind, category_id, id);

-- D3 统计口径校验：应返回 3 行、已归还 0（初始种子），完成一次交接后 returned 变为 1
SELECT kind, status, COUNT(*) AS cnt FROM item GROUP BY kind, status ORDER BY kind, status;
SELECT COUNT(*) AS returned FROM item WHERE kind = 'FOUND' AND status = 'RETURNED';

-- 不变式：同一物品的活动申请不得超过 1 条（期望无结果）
SELECT item_id, COUNT(*) AS active_count
FROM claim WHERE status IN ('PENDING','APPROVED')
GROUP BY item_id HAVING COUNT(*) > 1;