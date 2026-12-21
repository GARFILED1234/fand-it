package cn.fandit.message;

import cn.fandit.user.DemoIdentity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class Inbox {

    private final JdbcTemplate db;
    private final DemoIdentity actor;

    public Inbox(JdbcTemplate db, DemoIdentity actor) {
        this.db = db;
        this.actor = actor;
    }

    public void send(long recipient, long itemId, String body) {
        db.update(
            "INSERT INTO message(recipient_id,item_id,body) VALUES(?,?,?)",
            recipient,
            itemId,
            body
        );
    }

    public record Notice(
        long id,
        long itemId,
        String body,
        boolean read,
        String time
    ) {}

    @GetMapping("/api/messages")
    public List<Notice> recent() {
        return db.query("""
            SELECT id, item_id, body, read_at, created_at
            FROM message
            WHERE recipient_id = ?
            ORDER BY id DESC
            LIMIT 50
            """,
            (r, n) -> new Notice(
                r.getLong("id"),
                r.getLong("item_id"),
                r.getString("body"),
                r.getTimestamp("read_at") != null,
                r.getTimestamp("created_at").toString()
            ),
            actor.id()
        );
    }

    @PutMapping("/api/messages/{id}/read")
    public void read(@PathVariable long id) {
        db.update("""
            UPDATE message
            SET read_at = CURRENT_TIMESTAMP
            WHERE recipient_id = ?
              AND id = ?
              AND read_at IS NULL
            """,
            actor.id(),
            id
        );
    }

    public record Task(
        long id,
        long itemId,
        String title,
        String status,
        String time
    ) {}

    /**
     * pending=false：当前用户提交的所有认领申请。
     * pending=true：当前用户发布的招领帖中待处理的申请。
     */
    @GetMapping("/api/my/claims")
    public List<Task> tasks(
        @RequestParam(defaultValue = "false") boolean pending
    ) {
        String where = pending
            ? "i.owner_id = ? AND c.status IN ('PENDING','APPROVED')"
            : "c.applicant_id = ?";

        return db.query(
            """
            SELECT
                c.id,
                i.id,
                i.title,
                c.status,
                c.created_at
            FROM claim c
            JOIN item i ON c.item_id = i.id
            WHERE
            """ + where + """
            ORDER BY c.id DESC
            """,
            (r, n) -> new Task(
                r.getLong(1),
                r.getLong(2),
                r.getString(3),
                r.getString(4),
                r.getTimestamp(5).toString()
            ),
            actor.id()
        );
    }
}