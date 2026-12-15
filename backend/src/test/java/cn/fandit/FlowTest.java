package cn.fandit;

import cn.fandit.auth.Sessions;
import cn.fandit.user.CurrentUser.Profile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 原有流程测试（A/E 维护）。
 *
 * D 只改了一处：/api/items 改为分页对象后，第 34 行的 length() 断言改为 items.length()。
 * 其余用例与 v0.1 完全一致。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Transactional
class FlowTest {
    @Autowired MockMvc mvc;

    @Autowired Sessions sessions;
    private final java.util.Map<Integer,String> tokens = new java.util.HashMap<>();

    private String token(int id) {
        return tokens.computeIfAbsent(id, key -> "Bearer " + sessions.start(
                new Profile(key, null, "fixture", "USER")).token());
    }

    @Test void matchAndSearch() throws Exception {
        mvc.perform(get("/api/items").param("q","耳机"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/items/1/matches")).andExpect(jsonPath("$[0].score").value(100))
                .andExpect(jsonPath("$[0].item.id").value(2));
        mvc.perform(get("/api/items/999")).andExpect(status().isNotFound());
    }

    @Test void publish() throws Exception {
        String body = """
                {"kind":"LOST","title":"钢笔","categoryId":3,"locationId":1,
                "color":"红色","description":"测试","eventDate":"2025-01-01"}
                """;
        mvc.perform(post("/api/items").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/items").header("Authorization",token(1)).contentType("application/json")
                .content("{}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/items").header("Authorization",token(3)).contentType("application/json")
                .content(body)).andExpect(status().isCreated()).andExpect(jsonPath("$.ownerId").value(3))
                .andExpect(jsonPath("$.title").value("钢笔"));
    }

    private ResultActions change(int user, String action, long claim) throws Exception {
        return mvc.perform(post("/api/items/2/claim").header("Authorization",token(user)).contentType("application/json")
                .content("{\"action\":\"" + action + "\",\"proof\":\"海星\",\"claimId\":" + claim + "}"));
    }

    private long current() throws Exception {
        String body = mvc.perform(get("/api/items/2/claim").header("Authorization",token(2)))
                .andExpect(jsonPath("$.proof").value("海星")).andReturn().getResponse().getContentAsString();
        return new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).get("id").asLong();
    }

    @Test void reviewAndReturn() throws Exception {
        change(2,"APPLY",0).andExpect(status().isForbidden());
        change(1,"APPLY",0).andExpect(status().isOk());
        change(3,"APPLY",0).andExpect(status().isConflict());
        mvc.perform(get("/api/items/2/claim").header("Authorization",token(3))).andExpect(content().string(""));
        long id = current();
        change(1,"APPROVE",id).andExpect(status().isForbidden());
        change(2,"RETURN",id).andExpect(status().isConflict());
        change(2,"APPROVE",id).andExpect(jsonPath("$.status").value("APPROVED"));
        change(2,"RETURN",id).andExpect(jsonPath("$.status").value("RETURNED"));
        mvc.perform(get("/api/messages").header("Authorization",token(1))).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/items/1/matches")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void staleReview() throws Exception {
        change(1,"APPLY",0).andExpect(status().isOk());
        long id = current();
        change(2,"REJECT",id).andExpect(jsonPath("$.status").value("OPEN"));
        change(3,"APPLY",0).andExpect(status().isOk());
        change(2,"APPROVE",id).andExpect(status().isConflict());
    }
}