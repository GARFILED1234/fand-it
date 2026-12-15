package cn.fandit.user;

import cn.fandit.auth.Sessions;
import cn.fandit.user.CurrentUser.Profile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/users/me")
public class AccountController {
    private final JdbcTemplate db;
    private final CurrentUser actor;
    private final PasswordEncoder passwords;
    private final Sessions sessions;

    public AccountController(JdbcTemplate db, CurrentUser actor, PasswordEncoder passwords, Sessions sessions) {
        this.db = db;
        this.actor = actor;
        this.passwords = passwords;
        this.sessions = sessions;
    }

    public record Edit(@NotBlank @Size(max=40) @Pattern(regexp="[^\\p{Cc}]+") String nickname) {}
    public record PasswordChange(@NotBlank @Size(max=128) String currentPassword,
                                 @NotBlank @Size(min=8,max=128) String newPassword) {
        @Override public String toString() { return "PasswordChange[redacted]"; }
    }

    @GetMapping
    public Profile me() { return actor.session().user(); }

    private String lockAccount(long id) {
        return db.query("SELECT password_hash FROM app_user WHERE id=? AND enabled=TRUE FOR UPDATE",
                (rs,n) -> rs.getString(1), id).stream().filter(java.util.Objects::nonNull).findFirst()
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "请重新登录"));
    }

    @PutMapping
    @Transactional
    public Profile edit(@Valid @RequestBody Edit input) {
        Profile user = me();
        lockAccount(user.id());
        String nickname = input.nickname().strip();
        db.update("UPDATE app_user SET nickname=? WHERE id=? AND enabled=TRUE", nickname, user.id());
        return new Profile(user.id(), user.username(), nickname, user.role());
    }

    @PutMapping("/password")
    @ResponseStatus(NO_CONTENT)
    @Transactional
    public void changePassword(@Valid @RequestBody PasswordChange input) {
        long id = actor.id();
        if (!passwords.matches(input.currentPassword(), lockAccount(id)))
            throw new ResponseStatusException(BAD_REQUEST, "当前密码不正确");
        if (input.currentPassword().equals(input.newPassword()))
            throw new ResponseStatusException(BAD_REQUEST, "新密码不能与当前密码相同");
        db.update("UPDATE app_user SET password_hash=? WHERE id=?", passwords.encode(input.newPassword()), id);
        sessions.revokeAll(id);
    }
}
