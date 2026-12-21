package cn.fandit.user;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    public record Profile(long id, String username, String nickname, String role) {}
    public record Session(Profile user, String tokenId) {}

    public Session session() {
        return (Session) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    public long id() { return session().user().id(); }
}
