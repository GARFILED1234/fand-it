package cn.fandit.user;

import cn.fandit.auth.Sessions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {
    private final JdbcTemplate db;
    private final CurrentUser actor;
    private final Sessions sessions;

    public AdminUserController(JdbcTemplate db, CurrentUser actor, Sessions sessions) {
        this.db = db;
        this.actor = actor;
        this.sessions = sessions;
    }

    public record User(long id, String username, String nickname, String role, boolean enabled, Instant createdAt) {}
    public record Page(List<User> users, long total, int page, int size) {}
    public record StatusChange(@NotNull Boolean enabled, @NotBlank @Size(max=200) String reason) {}
    public record Log(long id, long actorId, long targetId, String action, String reason, Instant createdAt) {}

    private static final String FIELDS = "SELECT id,username,nickname,role_code,enabled,created_at ";
    private static final String REGISTERED = "FROM app_user WHERE username IS NOT NULL ";
    private static final RowMapper<User> USER = (rs,n) -> new User(rs.getLong(1), rs.getString(2),
            rs.getString(3), rs.getString(4), rs.getBoolean(5), rs.getTimestamp(6).toInstant());

    @GetMapping
    @Transactional(readOnly = true)
    public Page list(@RequestParam(defaultValue="") String q, @RequestParam(defaultValue="1") int page,
                     @RequestParam(defaultValue="10") int size, @RequestParam(required=false) Boolean enabled) {
        if (page < 1 || size < 1 || size > 50 || q.length() > 40)
            throw new ResponseStatusException(BAD_REQUEST, "页码至少为 1，每页 1–50 条，关键词最多 40 字");
        String where = REGISTERED + """
                AND (LOCATE(LOWER(?),LOWER(username))>0 OR LOCATE(LOWER(?),LOWER(nickname))>0)
                AND (? IS NULL OR enabled=?)
                """;
        String keyword = q.strip();
        long total = db.queryForObject("SELECT COUNT(*) " + where, Long.class, keyword, keyword, enabled, enabled);
        List<User> users = db.query(FIELDS + where + " ORDER BY id DESC LIMIT ? OFFSET ?", USER,
                keyword, keyword, enabled, enabled, size, (long) (page - 1) * size);
        return new Page(users, total, page, size);
    }

    private User find(long id, boolean lock) {
        return db.query(FIELDS + REGISTERED + "AND id=?" + (lock ? " FOR UPDATE" : ""), USER, id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "注册账号不存在"));
    }

    @GetMapping("/{id}")
    public User detail(@PathVariable long id) { return find(id, false); }

    @PutMapping("/{id}/status")
    @Transactional
    public User changeStatus(@PathVariable long id, @Valid @RequestBody StatusChange input) {
        User target = find(id, true);
        if (id == actor.id() || !"USER".equals(target.role()))
            throw new ResponseStatusException(FORBIDDEN, "只能管理其他普通用户");
        if (target.enabled() == input.enabled()) return target;
        db.update("UPDATE app_user SET enabled=? WHERE id=?", input.enabled(), id);
        if (!input.enabled()) sessions.revokeAll(id);
        db.update("INSERT INTO operation_log(actor_id,action_code,target_id,reason) VALUES(?,?,?,?)",
                actor.id(), input.enabled() ? "USER_ENABLE" : "USER_DISABLE", id, input.reason().strip());
        return find(id, false);
    }

    @GetMapping("/{id}/logs")
    public List<Log> logs(@PathVariable long id) {
        find(id, false);
        return db.query("""
                SELECT id,actor_id,target_id,action_code,reason,created_at FROM operation_log
                WHERE target_id=? AND action_code IN ('USER_ENABLE','USER_DISABLE')
                ORDER BY id DESC LIMIT 50
                """, (rs,n) -> new Log(rs.getLong(1),rs.getLong(2),rs.getLong(3),rs.getString(4),
                rs.getString(5),rs.getTimestamp(6).toInstant()), id);
    }
}
