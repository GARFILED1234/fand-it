package cn.fandit.auth;

import cn.fandit.user.CurrentUser.Profile;
import cn.fandit.user.CurrentUser.Session;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Sessions {
    public record Login(String token, Instant expiresAt, Profile user) {}

    private final JwtEncoder encoder;
    private final JdbcTemplate db;

    public Sessions(JwtEncoder encoder, JdbcTemplate db) {
        this.encoder = encoder;
        this.db = db;
    }

    @Transactional
    public Login start(Profile user) {
        Instant now = Instant.ofEpochSecond(Instant.now().getEpochSecond());
        Instant expires = now.plusSeconds(7200);
        String id = UUID.randomUUID().toString();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(SecurityConfig.ISSUER)
                .subject(Long.toString(user.id())).id(id).issuedAt(now).expiresAt(expires).build();
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        db.update("DELETE FROM auth_session WHERE expires_at<=?", now.getEpochSecond());
        db.update("INSERT INTO auth_session(token_id,user_id,expires_at) VALUES(?,?,?)",
                id, user.id(), expires.getEpochSecond());
        return new Login(token, expires, user);
    }

    // Recheck the session and current database role on every authenticated request.
    UsernamePasswordAuthenticationToken authenticate(Jwt jwt) {
        if (jwt.getExpiresAt() == null || jwt.getId() == null || jwt.getSubject() == null)
            throw new InvalidBearerTokenException("Incomplete token");
        Profile user = db.query("""
                SELECT u.id,u.username,u.nickname,u.role_code
                FROM auth_session s JOIN app_user u ON u.id=s.user_id
                WHERE s.token_id=? AND s.expires_at>? AND u.enabled=TRUE
                """, (r,n) -> new Profile(r.getLong(1), r.getString(2), r.getString(3), r.getString(4)),
                jwt.getId(), Instant.now().getEpochSecond()).stream()
                .filter(u -> Long.toString(u.id()).equals(jwt.getSubject()))
                .findFirst().orElseThrow(() -> new InvalidBearerTokenException("Invalid session"));
        return UsernamePasswordAuthenticationToken.authenticated(new Session(user, jwt.getId()), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
    }

    public void revokeAll(long userId) {
        db.update("DELETE FROM auth_session WHERE user_id=?", userId);
    }

    void end(Session current) {
        db.update("DELETE FROM auth_session WHERE token_id=? AND user_id=?", current.tokenId(), current.user().id());
    }
}
