package cn.fandit.admin;

import cn.fandit.user.CurrentUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import static org.springframework.http.HttpStatus.*;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class BoardAdmin {
    private final JdbcTemplate db;
    private final CurrentUser actor;
    public BoardAdmin(JdbcTemplate db, CurrentUser actor) { this.db=db; this.actor=actor; }

    @Bean
    @Profile("demo")
    ApplicationRunner previewAdmin(PasswordEncoder encoder) {
        return args -> {
            String pass=System.getenv("FANDIT_PREVIEW_PASSWORD");
            if(pass!=null && pass.length()>=12)
                db.update("INSERT INTO app_user(username,nickname,password_hash,role_code) VALUES('board_admin','联调管理员',?,'ADMIN')",encoder.encode(pass));
        };
    }

    public record Post(long id,String title,String description,String status,long ownerId) {}
    @GetMapping("/posts")
    public List<Post> posts(){
        return db.query("SELECT id,title,description,status,owner_id FROM item ORDER BY id DESC",
            (r,n)->new Post(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getLong(5)));
    }
    public record Decision(boolean hidden,String reason) {}
    @PutMapping("/posts/{id}")
    @Transactional
    public void moderate(@PathVariable long id,@RequestBody Decision d){
        if(d.reason()==null || d.reason().isBlank() || d.reason().length()>200)
            throw new ResponseStatusException(BAD_REQUEST,"请填写 1 至 200 字处理原因");
        String next=d.hidden()?"HIDDEN":"OPEN";
        if(db.update("UPDATE item SET status=? WHERE id=? AND status=?",next,id,d.hidden()?"OPEN":"HIDDEN")!=1)
            throw new ResponseStatusException(CONFLICT,"状态已变化，只允许下架开放帖子或恢复已下架帖子");
        db.update("INSERT INTO operation_log(actor_id,action_code,target_id,reason) VALUES(?,?,?,?)",
            actor.id(),d.hidden()?"ITEM_HIDE":"ITEM_RESTORE",id,d.reason().strip());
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
