package cn.fandit.file;

import cn.fandit.user.CurrentUser;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class ImageService {
    private static final Duration LIFETIME = Duration.ofHours(24);
    private final JdbcTemplate db;
    private final ImageStore store;
    private final CurrentUser actor;

    public ImageService(JdbcTemplate db, ImageStore store, CurrentUser actor) {
        this.db = db;
        this.store = store;
        this.actor = actor;
    }

    public record Upload(UUID id, Instant expiresAt) {}

    private long cutoff() {
        return Instant.now().minus(LIFETIME).getEpochSecond();
    }

    @Transactional
    public Upload upload(byte[] normalized) {
        UUID key = UUID.randomUUID();
        long now = Instant.now().getEpochSecond();
        db.update("INSERT INTO item_image(uploader_id,storage_key,uploaded_at) VALUES(?,?,?)",
                actor.id(), key.toString(), now);
        store.save(key, normalized);
        return new Upload(key, Instant.ofEpochSecond(now).plus(LIFETIME));
    }

    // Only for an authenticated owner. AI callers must also obtain explicit consent.
    public byte[] readDraft(UUID key) {
        return readOwn(key, true);
    }

    public byte[] readOwn(UUID key) {
        return readOwn(key, false);
    }

    private byte[] readOwn(UUID key, boolean draftOnly) {
        Integer count = db.queryForObject("""
                SELECT COUNT(*) FROM item_image WHERE storage_key=? AND uploader_id=?
                AND ((item_id IS NULL AND uploaded_at>?) OR (item_id IS NOT NULL AND ?=FALSE))
                """, Integer.class, key.toString(), actor.id(), cutoff(), draftOnly);
        if (count == null || count != 1) throw unavailable();
        return store.read(key);
    }

    public byte[] published(long itemId) {
        UUID key = db.query("SELECT im.storage_key FROM item_image im JOIN item i ON i.id=im.item_id WHERE i.id=? AND i.status!='HIDDEN'",
                (r,n) -> UUID.fromString(r.getString(1)), itemId)
                .stream().findFirst().orElseThrow(this::unavailable);
        return store.read(key);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void attach(UUID key, long itemId) {
        int changed = db.update("""
                UPDATE item_image SET item_id=? WHERE storage_key=? AND uploader_id=?
                AND item_id IS NULL AND uploaded_at>?
                """, itemId, key.toString(), actor.id(), cutoff());
        if (changed != 1) throw new ResponseStatusException(CONFLICT, "图片不可用，请重新上传或移除图片");
        // Missing files must roll back both the association and the new item.
        store.read(key);
    }

    @Transactional
    public void discard(UUID key) {
        if (db.update("DELETE FROM item_image WHERE storage_key=? AND uploader_id=? AND item_id IS NULL",
                key.toString(), actor.id()) != 1) throw unavailable();
        store.deleteAfterCommit(key);
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    @Transactional
    public void expireDrafts() {
        long cutoff = cutoff();
        var keys = db.queryForList("""
                SELECT storage_key FROM item_image WHERE item_id IS NULL AND uploaded_at<=?
                ORDER BY uploaded_at LIMIT 500
                """, String.class, cutoff);
        for (String key : keys) {
            if (db.update("DELETE FROM item_image WHERE storage_key=? AND item_id IS NULL AND uploaded_at<=?",
                    key, cutoff) == 1) store.deleteAfterCommit(UUID.fromString(key));
        }
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(NOT_FOUND, "图片不存在或不可访问");
    }
}
