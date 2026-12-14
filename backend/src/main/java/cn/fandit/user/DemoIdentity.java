package cn.fandit.user;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpServletRequest;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

/** Only for local exercises. Replace this adapter with a verified principal before sharing. */
@Component
@RequestScope
public class DemoIdentity {
    private final HttpServletRequest request;
    public DemoIdentity(HttpServletRequest request) { this.request = request; }

    public long id() {
        String value = request.getHeader("X-Demo-User");
        if (value == null || !value.matches("[123]")) {
            throw new ResponseStatusException(UNAUTHORIZED, "请选择演示身份");
        }
        return Long.parseLong(value);
    }
}
