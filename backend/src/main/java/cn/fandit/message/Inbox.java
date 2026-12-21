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
        db.update("INSERT INTO message(recipient_id,item_id,body) VALUES(?,?,?)", recipient, itemId, body);
    }

    public record Notice(long id, long itemId, String body) {}

    @GetMapping("/api/messages")
    public List<Notice> recent() {
        return db.query("SELECT id,item_id,body FROM message WHERE recipient_id=? ORDER BY id DESC LIMIT 50",
                (r,n) -> new Notice(r.getLong(1),r.getLong(2),r.getString(3)), actor.id());
    }
}
