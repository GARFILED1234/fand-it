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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Transactional
class FlowTest {
    @Autowired MockMvc mvc;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;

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

    @Test void pageBoundsAndOwnerOnlyEdit() throws Exception {
        mvc.perform(get("/api/items?page=2147483647&size=2147483647"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.size").value(50));
        mvc.perform(get("/api/items?page=-2&size=0&q=耳机"))
                .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.pages").value(2));
        String body = "{\"title\":\" 新标题 \"}";
        mvc.perform(patch("/api/items/2").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/items/2").header("Authorization",token(1)).contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        for (String invalid : new String[]{"{}", "{\"title\":\"　\"}", "{\"title\":\"标题\",\"ownerId\":1}",
                "{\"status\":\"OPEN\"}", "{\"categoryId\":6}", "{\"eventDate\":\"2999-01-01\"}"}) {
            mvc.perform(patch("/api/items/2").header("Authorization",token(2)).contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(patch("/api/items/2").header("Authorization",token(2)).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("新标题"))
                .andExpect(jsonPath("$.kind").value("FOUND")).andExpect(jsonPath("$.ownerId").value(2));
        change(1,"APPLY",0).andExpect(status().isOk());
        mvc.perform(patch("/api/items/2").header("Authorization",token(2)).contentType("application/json").content(body))
                .andExpect(status().isConflict());
    }

    @Test void claimHistoryAndPendingAreScopedAndRedacted() throws Exception {
        change(1,"APPLY",0).andExpect(status().isOk());
        long id = current();
        String path = "/api/my/claims", pending = path + "?pending=true";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(pending).header("Authorization",token(2))).andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].proof").doesNotExist());
        mvc.perform(get(pending).header("Authorization",token(3))).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(path).header("Authorization",token(2))).andExpect(jsonPath("$").isEmpty());
        change(2,"REJECT",id).andExpect(status().isOk());
        mvc.perform(get(pending).header("Authorization",token(2))).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(path).header("Authorization",token(1))).andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].proof").doesNotExist());
    }

    private ResultActions moderate(int user, boolean hidden, String reason) throws Exception {
        return mvc.perform(put("/api/admin/posts/2").header("Authorization",token(user)).contentType("application/json")
                .content("{\"hidden\":"+hidden+",\"reason\":\""+reason+"\"}"));
    }

    @Test void moderationExcludesHiddenItemsAndAuditsChanges() throws Exception {
        db.update("UPDATE app_user SET role_code='ADMIN' WHERE id=3");
        moderate(1,true,"违规").andExpect(status().isForbidden());
        moderate(3,true," ").andExpect(status().isBadRequest());
        moderate(3,true,"违规").andExpect(status().isNoContent());
        moderate(3,true,"重复").andExpect(status().isConflict());
        mvc.perform(get("/api/items/2")).andExpect(status().isNotFound());
        mvc.perform(get("/api/items?q=耳机")).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/items/1/matches")).andExpect(jsonPath("$").isEmpty());
        change(1,"APPLY",0).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/stats").header("Authorization",token(3))).andExpect(jsonPath("$.hidden").value(1));
        moderate(3,false,"复核").andExpect(status().isNoContent());
        mvc.perform(get("/api/items/2")).andExpect(jsonPath("$.status").value("OPEN"));
        mvc.perform(get("/api/admin/moderation").header("Authorization",token(3)))
                .andExpect(jsonPath("$[0].action").value("ITEM_RESTORE"))
                .andExpect(jsonPath("$[1].reason").value("违规"));
        change(1,"APPLY",0).andExpect(status().isOk());
        moderate(3,true,"违规").andExpect(status().isConflict());
        change(2,"REJECT",current()).andExpect(status().isOk());
        moderate(3,true,"复查").andExpect(status().isNoContent());
        mvc.perform(get("/api/my/claims").header("Authorization",token(1)))
                .andExpect(jsonPath("$[0].title").doesNotExist())
                .andExpect(jsonPath("$[0].status").value("REJECTED"));
    }
}
