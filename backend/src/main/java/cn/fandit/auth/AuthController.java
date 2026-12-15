package cn.fandit.auth;

import cn.fandit.user.CurrentUser;
import cn.fandit.user.CurrentUser.Profile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Locale;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final JdbcTemplate db;
    private final PasswordEncoder passwords;
    private final Sessions sessions;
    private final CurrentUser actor;
    private final String dummy;

    public AuthController(JdbcTemplate db, PasswordEncoder passwords, Sessions sessions, CurrentUser actor) {
        this.db = db;
        this.passwords = passwords;
        this.sessions = sessions;
        this.actor = actor;
        this.dummy = passwords.encode("unused");
    }

    public record Credentials(
            @NotNull @Pattern(regexp="[a-zA-Z0-9_]{3,32}") String username,
            @NotBlank @Size(min=8,max=128) String password) {
        String loginName() { return username.toLowerCase(Locale.ROOT); }
        @Override public String toString() { return "Credentials[redacted]"; }
    }

    private record Account(Profile profile, String hash, boolean enabled) {}

    @PostMapping("/auth/register")
    @ResponseStatus(CREATED)
    public Profile register(@Valid @RequestBody Credentials input) {
        String name = input.loginName();
        if ("admin".equals(name)) throw new ResponseStatusException(CONFLICT, "用户名不可用");
        try {
            db.update("INSERT INTO app_user(username,nickname,password_hash,role_code) VALUES(?,?,?,'USER')",
                    name, input.username(), passwords.encode(input.password()));
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(CONFLICT, "用户名不可用");
        }
        return account(name).profile();
    }

    @PostMapping("/auth/login")
    @Transactional
    public Sessions.Login login(@Valid @RequestBody Credentials input) {
        Account found = account(input.loginName());
        if (!passwords.matches(input.password(), found == null ? dummy : found.hash()) || found == null)
            throw new ResponseStatusException(UNAUTHORIZED, "用户名或密码错误");
        if (!found.enabled()) throw new ResponseStatusException(FORBIDDEN, "账号已禁用，请联系管理员");
        return sessions.start(found.profile());
    }

    private Account account(String name) {
        // Serialize session creation with password resets and administrative status changes.
        return db.query("SELECT id,username,nickname,role_code,password_hash,enabled FROM app_user WHERE username=? FOR UPDATE",
                (r,n) -> new Account(new Profile(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)),
                        r.getString(5), r.getBoolean(6)), name).stream().findFirst().orElse(null);
    }

    @GetMapping({"/auth/me", "/admin/me"})
    public Profile me() { return actor.session().user(); }

    @PostMapping("/auth/logout")
    @ResponseStatus(NO_CONTENT)
    public void logout() { sessions.end(actor.session()); }

    // Optional local admin for the in-memory lab. Never bootstrap a persistent administrator.
    @Bean
    @org.springframework.context.annotation.Profile("demo & !mysql")
    ApplicationRunner demoAdmin(Environment env) {
        return args -> {
            String password = env.getProperty("FANDIT_DEMO_ADMIN_PASSWORD");
            if (password == null) return;
            if (password.isBlank() || password.length() < 12 || password.length() > 128)
                throw new IllegalArgumentException("FANDIT_DEMO_ADMIN_PASSWORD needs 12-128 characters");
            db.update("INSERT INTO app_user(username,nickname,password_hash,role_code) VALUES('admin','管理员',?,'ADMIN')",
                    passwords.encode(password));
        };
    }
}
