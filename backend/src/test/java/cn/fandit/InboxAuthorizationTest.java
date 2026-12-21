package cn.fandit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fandit_inbox_test;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Transactional
class InboxAuthorizationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate db;

    @Test
    void claimsAreVisibleOnlyToApplicantAndItemOwner() throws Exception {
        db.update(
            "INSERT INTO claim(item_id, applicant_id, proof, status) VALUES(2, 1, '测试特征', 'PENDING')"
        );

        // 申请人可以查看自己的申请
        mvc.perform(get("/api/my/claims")
                .header("X-Demo-User", "1")
                .param("pending", "false"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].itemId").value(2))
            .andExpect(jsonPath("$[0].status").value("PENDING"));

        // 物品发布者可以查看待处理申请
        mvc.perform(get("/api/my/claims")
                .header("X-Demo-User", "2")
                .param("pending", "true"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].itemId").value(2));

        // 申请人不能把自己的申请当作发布者待办
        mvc.perform(get("/api/my/claims")
                .header("X-Demo-User", "1")
                .param("pending", "true"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        // 发布者不能把别人的申请当作自己的申请
        mvc.perform(get("/api/my/claims")
                .header("X-Demo-User", "2")
                .param("pending", "false"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        // 无关用户不能查看该申请
        mvc.perform(get("/api/my/claims")
                .header("X-Demo-User", "3")
                .param("pending", "false"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(get("/api/my/claims")
                .header("X-Demo-User", "3")
                .param("pending", "true"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void messagesCanOnlyBeReadByTheirRecipient() throws Exception {
        String body = "InboxAuthorizationTest 消息";

        db.update(
            "INSERT INTO message(recipient_id, item_id, body) VALUES(1, 1, ?)",
            body
        );

        Long messageId = db.queryForObject(
            "SELECT id FROM message WHERE recipient_id = 1 AND body = ?",
            Long.class,
            body
        );

        // 用户 1 能看到自己的消息，初始状态未读
        mvc.perform(get("/api/messages")
                .header("X-Demo-User", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].body").value(body))
            .andExpect(jsonPath("$[0].read").value(false));

        // 用户 2 看不到用户 1 的消息
        mvc.perform(get("/api/messages")
                .header("X-Demo-User", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.body == '" + body + "')]").doesNotExist());

        // 用户 2 尝试标记用户 1 的消息，不应成功修改数据
        mvc.perform(put("/api/messages/" + messageId + "/read")
                .header("X-Demo-User", "2"))
            .andExpect(status().isOk());

        db.queryForObject(
            "SELECT read_at FROM message WHERE id = ?",
            (rs, rowNum) -> {
                org.junit.jupiter.api.Assertions.assertNull(rs.getTimestamp(1));
                return 1;
            },
            messageId
        );

        // 消息接收者用户 1 可以标记已读
        mvc.perform(put("/api/messages/" + messageId + "/read")
                .header("X-Demo-User", "1"))
            .andExpect(status().isOk());

        // 再次查询应显示已读
        mvc.perform(get("/api/messages")
                .header("X-Demo-User", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].body").value(body))
            .andExpect(jsonPath("$[0].read").value(true));
    }
}