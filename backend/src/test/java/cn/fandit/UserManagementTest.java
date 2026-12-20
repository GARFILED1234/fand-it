package cn.fandit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Transactional
class UserManagementTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;

    private static final String PASS = "testing-password";
    private static final String AUTH = "Authorization";
    private static final String ME = "/api/users/me";
    private static final String USERS = "/api/admin/users";

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private ResultActions credentials(String action, String name, String password) throws Exception {
        return mvc.perform(post("/api/auth/"+action).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("username", name, "password", password))));
    }

    private long register(String name) throws Exception {
        return body(credentials("register",name,PASS).andExpect(status().isCreated())).get("id").asLong();
    }

    private String login(String name) throws Exception {
        return "Bearer " + body(credentials("login",name,PASS).andExpect(status().isOk())).get("token").asText();
    }

    private String admin(String name) throws Exception {
        db.update("UPDATE app_user SET role_code='ADMIN' WHERE id=?",register(name));
        return login(name);
    }

    private ResultActions update(String uri, String token, Object payload) throws Exception {
        return mvc.perform(put(uri).header(AUTH,token).contentType("application/json")
                .content(json.writeValueAsBytes(payload)));
    }

    @Test void profileOnlyChangesOwnNickname() throws Exception {
        long own = register("student"), other = register("other");
        String auth = login("student");
        mvc.perform(get(ME)).andExpect(status().isUnauthorized());
        update(ME,auth,Map.of("nickname","  小林同学  ","username","newname","id",other,"role","ADMIN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(own))
                .andExpect(jsonPath("$.role").value("USER")).andExpect(jsonPath("$.username").value("student"));
        update(ME,auth,Map.of("nickname","   ")).andExpect(status().isBadRequest());
        update(ME,auth,Map.of("nickname","x".repeat(41))).andExpect(status().isBadRequest());
        mvc.perform(get(ME).header(AUTH,auth)).andExpect(jsonPath("$.nickname").value("小林同学"));
        assertEquals("other",db.queryForObject("SELECT nickname FROM app_user WHERE id=?",String.class,other));
    }

    @Test void passwordChangeEndsAllSessions() throws Exception {
        register("student");
        String a = login("student"), b = login("student");
        String path = ME+"/password", next = "changed-password";
        for (var invalid : new String[][] {{"incorrect",next},{PASS,PASS},{PASS,"short"}}) {
            update(path,a,Map.of("currentPassword",invalid[0],"newPassword",invalid[1]))
                    .andExpect(status().isBadRequest());
        }
        update(path,a,Map.of("currentPassword",PASS,"newPassword",next)).andExpect(status().isNoContent());
        for (String token : new String[]{a,b})
            mvc.perform(get(ME).header(AUTH,token)).andExpect(status().isUnauthorized());
        credentials("login","student",PASS).andExpect(status().isUnauthorized());
        credentials("login","student",next).andExpect(status().isOk());
    }

    @Test void listFiltersAndAuthorization() throws Exception {
        String manager = admin("manager");
        long first = register("test_1"), second = register("test_2");
        String member = login("test_1"), path = USERS+"/"+first;
        update(ME,member,Map.of("nickname","测试名字")).andExpect(status().isOk());
        for (String url : new String[]{USERS,path,path+"/logs"}) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
            mvc.perform(get(url).header(AUTH,member)).andExpect(status().isForbidden());
        }
        update(path+"/status",member,Map.of("enabled",false,"reason","禁止越权")).andExpect(status().isForbidden());
        mvc.perform(get(USERS).header(AUTH,manager).param("q","TEST_").param("size","1"))
                .andExpect(jsonPath("$.total").value(2)).andExpect(jsonPath("$.users[0].id").value(second));
        mvc.perform(get(USERS).header(AUTH,manager).param("q","测试名"))
                .andExpect(jsonPath("$.users[0].id").value(first)).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get(USERS).header(AUTH,manager).param("page","0")).andExpect(status().isBadRequest());
        mvc.perform(get(USERS).header(AUTH,manager).param("size","51")).andExpect(status().isBadRequest());
        mvc.perform(get(path).header(AUTH,manager)).andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordHash").doesNotExist()).andExpect(jsonPath("$.token").doesNotExist());
        mvc.perform(get(USERS+"/1").header(AUTH,manager)).andExpect(status().isNotFound());
    }

    @Test void suspensionIsAuditedAndRestoringDoesNotReviveTokens() throws Exception {
        String manager = admin("manager");
        long managerId = body(mvc.perform(get(ME).header(AUTH,manager))).get("id").asLong();
        long target = register("member");
        String session = login("member"), second = login("member");
        String path = USERS + "/" + target;
        var disable = Map.of("enabled",false,"reason","违规测试");
        update(USERS+"/"+managerId+"/status",manager,disable).andExpect(status().isForbidden());
        update(path+"/status",manager,Map.of("enabled",false,"reason"," ")).andExpect(status().isBadRequest());
        update(path+"/status",manager,disable).andExpect(jsonPath("$.enabled").value(false));
        update(path+"/status",manager,disable).andExpect(status().isOk());
        credentials("login","member",PASS).andExpect(status().isForbidden());
        credentials("login","member","wrong-password").andExpect(status().isUnauthorized());
        mvc.perform(get(USERS).header(AUTH,manager).param("enabled","false"))
                .andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.users[0].id").value(target));
        mvc.perform(get("/api/messages").header(AUTH,session)).andExpect(status().isUnauthorized());
        update(path+"/status",manager,Map.of("enabled",true,"reason","复核通过")).andExpect(jsonPath("$.enabled").value(true));
        for (String token : new String[]{session,second})
            mvc.perform(get(ME).header(AUTH,token)).andExpect(status().isUnauthorized());
        login("member");
        mvc.perform(get(path+"/logs").header(AUTH,manager)).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].action").value("USER_ENABLE"))
                .andExpect(jsonPath("$[1].action").value("USER_DISABLE"))
                .andExpect(jsonPath("$[1].actorId").value(managerId))
                .andExpect(jsonPath("$[1].reason").value("违规测试"));
    }
}
