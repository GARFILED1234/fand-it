package cn.fandit;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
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
class AuthTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtEncoder encoder;
    @Autowired JwtDecoder decoder;

    private static final String BODY = """
            {"username":"Student_1","password":"local-test-pass","role":"ADMIN","id":1}
            """;

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post("/api/auth/"+path).contentType("application/json").content(body));
    }

    private long register() throws Exception {
        String body = send("register",BODY).andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER")).andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private String login() throws Exception {
        String body = send("login",BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("student_1"))
                .andExpect(jsonPath("$.user.hash").doesNotExist()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    @Test void registrationAndPasswords() throws Exception {
        send("register",BODY.replace("local-test-pass","tiny")).andExpect(status().isBadRequest());
        send("register",BODY.replace("Student_1","bad name")).andExpect(status().isBadRequest());
        send("register",BODY.replace("Student_1","Admin")).andExpect(status().isConflict());
        long id = register();
        assertTrue(id>3);
        assertTrue(passwords.matches("local-test-pass",db.queryForObject(
                "SELECT password_hash FROM app_user WHERE id=?",String.class,id)));
        send("register",BODY.replace("Student_1","student_1")).andExpect(status().isConflict());
        send("login",BODY.replace("local-test-pass","wrong-pass")).andExpect(status().isUnauthorized());
        send("login",BODY.replace("Student_1","no_such_user")).andExpect(status().isUnauthorized());
    }

    @Test void roleAndOwnership() throws Exception {
        long id = register();
        String auth = login();
        mvc.perform(get("/api/auth/me").header("Authorization",auth)).andExpect(jsonPath("$.id").value(id));
        mvc.perform(get("/api/admin/me").header("Authorization",auth)).andExpect(status().isForbidden());
        mvc.perform(post("/api/items").header("Authorization",auth).header("X-Demo-User","1")
                .contentType("application/json").content("""
                {"ownerId":1,"kind":"LOST","title":"钢笔","categoryId":3,"locationId":1,
                 "color":"红色","description":"测试","eventDate":"2025-01-01"}
                """)).andExpect(status().isCreated()).andExpect(jsonPath("$.ownerId").value(id));
        db.update("UPDATE app_user SET role_code='ADMIN' WHERE id=?",id);
        mvc.perform(get("/api/admin/me").header("Authorization",auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
        db.update("UPDATE app_user SET role_code='USER' WHERE id=?",id);
        mvc.perform(get("/api/admin/me").header("Authorization",auth)).andExpect(status().isForbidden());
    }

    @Test void demoHeaderIsNotAuthentication() throws Exception {
        for (String path : new String[]{"/api/auth/me","/api/messages","/api/items/2/claim","/api/admin/me"}) {
            mvc.perform(get(path).header("X-Demo-User","2")).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").exists());
        }
        mvc.perform(post("/api/items/2/claim").header("X-Demo-User","1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/items/2")).andExpect(status().isOk());
    }

    @Test void logoutRevokesOnlyCurrentSession() throws Exception {
        register();
        String first = login(), second = login();
        mvc.perform(post("/api/auth/logout").header("Authorization",first)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization",first)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/items").header("Authorization",first)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization",second)).andExpect(status().isOk());
    }

    @Test void invalidOrExpiredToken() throws Exception {
        register();
        String auth = login();
        Jwt original = decoder.decode(auth.substring(7));
        Instant past = Instant.now().minusSeconds(600);
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("fandit").subject(original.getSubject()).id(original.getId())
                        .issuedAt(past).expiresAt(past.plusSeconds(1)).build())).getTokenValue();
        for (String invalid : new String[]{"Bearer broken", auth+"invalid", "Bearer "+expired}) {
            mvc.perform(get("/api/messages").header("Authorization",invalid)).andExpect(status().isUnauthorized());
        }
    }
}
