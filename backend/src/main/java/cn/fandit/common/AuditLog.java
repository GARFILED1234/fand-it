package cn.fandit.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 操作审计（D3）。
 *
 * operation_log 表在 v0.1 已建好但无人写入；D 在状态变更和编辑时补上记录，
 * 供管理端排查「谁在什么时候改了哪条帖子/哪次审核」。
 * 只记录动作编号和目标 ID，不记录证明原文，避免隐私泄露。
 */
@Component
public class AuditLog {
    private final JdbcTemplate db;

    public AuditLog(JdbcTemplate db) {
        this.db = db;
    }

    public void write(long actorId, String action, Long targetId) {
        db.update("INSERT INTO operation_log(actor_id,action_code,target_id) VALUES(?,?,?)",
                actorId, action, targetId);
    }
}