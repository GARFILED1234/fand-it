package cn.fandit.admin;

import cn.fandit.item.ItemMapper;
import cn.fandit.user.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.http.HttpStatus.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminStatsController {
    private final JdbcTemplate db;
    private final CurrentUser actor;

    private final ItemMapper items;

    public AdminStatsController(JdbcTemplate db, CurrentUser actor, ItemMapper items) {
        this.items = items;
        this.db = db;
        this.actor = actor;
    }

    public record Post(long id,String title,String description,String status,long ownerId) {}
    @GetMapping("/posts")
    public List<Post> posts(){
        return db.query("SELECT id,title,description,status,owner_id FROM item ORDER BY id DESC",
            (r,n)->new Post(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getLong(5)));
    }

    public record Decision(@NotNull Boolean hidden, @NotBlank @Size(max=200) String reason) {}

    @PutMapping("/posts/{id}")
    @Transactional
    @ResponseStatus(NO_CONTENT)
    public void moderate(@PathVariable long id, @Valid @RequestBody Decision decision) {
        boolean hide = decision.hidden();
        int changed = items.transition(id, hide ? "OPEN" : "HIDDEN", hide ? "HIDDEN" : "OPEN");
        if (changed != 1) {
            if (db.queryForObject("SELECT COUNT(*) FROM item WHERE id=?", Integer.class, id) == 0)
                throw new ResponseStatusException(NOT_FOUND, "物品不存在");
            throw new ResponseStatusException(CONFLICT, "只允许下架开放帖子或恢复已下架帖子");
        }
        db.update("INSERT INTO operation_log(actor_id,action_code,target_id,reason) VALUES(?,?,?,?)",
                actor.id(), hide ? "ITEM_HIDE" : "ITEM_RESTORE", id, decision.reason().strip());
    }

    public record Log(long actor,String action,long target,String reason,String time){}
    @GetMapping("/moderation")
    public List<Log> logs(){
        return db.query("SELECT actor_id,action_code,target_id,reason,created_at FROM operation_log WHERE action_code IN ('ITEM_HIDE','ITEM_RESTORE','USER_DISABLE','USER_ENABLE') ORDER BY id DESC LIMIT 100",
            (r,n)->new Log(r.getLong(1),r.getString(2),r.getLong(3),r.getString(4),r.getTimestamp(5).toString()));
    }
    @GetMapping("/stats")
    public Map<String,Long> stats(){
        return db.queryForObject("""
            SELECT COUNT(CASE WHEN kind='LOST' THEN 1 END),
                   COUNT(CASE WHEN kind='FOUND' THEN 1 END),
                   COUNT(DISTINCT CASE WHEN kind='FOUND' AND status='RETURNED' THEN id END),
                   COUNT(CASE WHEN status='HIDDEN' THEN 1 END),
                   COUNT(CASE WHEN status='PENDING' THEN 1 END),
                   COUNT(CASE WHEN status='APPROVED' THEN 1 END) FROM item
            """,(r,n)->Map.of("lost",r.getLong(1),"found",r.getLong(2),"returned",r.getLong(3),
                "hidden",r.getLong(4),"pending",r.getLong(5),"approved",r.getLong(6)));
    }
}
