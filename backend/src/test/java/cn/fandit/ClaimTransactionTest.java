package cn.fandit;

import cn.fandit.auth.Sessions;
import cn.fandit.user.CurrentUser.Profile;
import jakarta.servlet.ServletException;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

// Each request needs its own real commit or rollback, outside a test transaction.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class ClaimTransactionTest {
    @Autowired MockMvc mvc;
    @Autowired Sessions sessions;
    @Autowired JdbcTemplate db;
    long item;

    @BeforeEach void createItem() {
        String title = UUID.randomUUID().toString();
        db.update("""
                INSERT INTO item(owner_id,kind,title,category_id,location_id,color,description,event_date)
                VALUES(2,'FOUND',?,1,1,'白','测试',CURRENT_DATE)
                """, title);
        item = db.queryForObject("SELECT id FROM item WHERE title=?",Long.class,title);
    }

    @AfterEach void clean() {
        db.update("DELETE FROM operation_log WHERE action_code='CLAIM_APPLY' AND target_id IN (SELECT id FROM claim WHERE item_id=?)",item);
        db.update("DELETE FROM message WHERE item_id=?",item);
        db.update("DELETE FROM claim WHERE item_id=?",item);
        db.update("DELETE FROM item WHERE id=?",item);
    }

    private String token(int id) {
        return "Bearer " + sessions.start(new Profile(id,null,"fixture","USER")).token();
    }

    private int apply(String token) throws Exception {
        return mvc.perform(post("/api/items/"+item+"/claim").header("Authorization",token)
                .contentType("application/json").content("{\"action\":\"APPLY\",\"proof\":\"特征\"}"))
                .andReturn().getResponse().getStatus();
    }

    private void checkState(String status, int count) {
        assertEquals(status,db.queryForObject("SELECT status FROM item WHERE id=?",String.class,item));
        assertEquals(count,db.queryForObject("SELECT COUNT(*) FROM claim WHERE item_id=?",Integer.class,item));
        assertEquals(count,db.queryForObject("SELECT COUNT(*) FROM message WHERE item_id=?",Integer.class,item));
        assertEquals(count,db.queryForObject("""
                SELECT COUNT(*) FROM operation_log l JOIN claim c ON c.id=l.target_id
                WHERE l.action_code='CLAIM_APPLY' AND c.item_id=? AND c.applicant_id=l.actor_id
                """,Integer.class,item));
    }

    @Test void onlyOneConcurrentApplicationCommits() throws Exception {
        String a=token(1), b=token(3);
        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> { barrier.await(5,TimeUnit.SECONDS); return apply(a); });
            var second = pool.submit(() -> { barrier.await(5,TimeUnit.SECONDS); return apply(b); });
            int x=first.get(10,TimeUnit.SECONDS), y=second.get(10,TimeUnit.SECONDS);
            assertEquals(200,Math.min(x,y));
            assertEquals(409,Math.max(x,y));
            checkState("PENDING",1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test void notificationFailureRollsBackApplication() throws Exception {
        db.execute("ALTER TABLE message ADD CONSTRAINT fail_claim_delivery CHECK (item_id <> "+item+")");
        try {
            var error = assertThrows(ServletException.class, () -> apply(token(1)));
            assertInstanceOf(DataIntegrityViolationException.class,error.getCause());
            checkState("OPEN",0);
        } finally {
            db.execute("ALTER TABLE message DROP CONSTRAINT fail_claim_delivery");
        }
    }
}
