package cn.fandit.file;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Component
class ImageStore {
    private static final Logger log = LoggerFactory.getLogger(ImageStore.class);
    private final Path root;
    private final boolean temporary;

    ImageStore(Environment env) throws IOException {
        temporary = env.matchesProfiles("demo") && !env.matchesProfiles("mysql");
        Path base = Path.of(env.getProperty("FANDIT_UPLOAD_DIR",
                Path.of(System.getProperty("user.home"), ".fandit", "uploads").toString())).toAbsolutePath();
        if (temporary && !env.containsProperty("FANDIT_UPLOAD_DIR")) {
            root = Files.createTempDirectory("fandit-demo-");
        } else {
            Files.createDirectories(base);
            root = temporary ? Files.createTempDirectory(base, "fandit-demo-") : base;
        }
    }

    Path path(UUID key) { return root.resolve(key + ".jpg"); }

    void save(UUID key, byte[] bytes) {
        try {
            Path file = Files.createFile(path(key));
            onCompletion(key, TransactionSynchronization.STATUS_ROLLED_BACK);
            Files.write(file, bytes);
        } catch (IOException e) {
            log.error("Image write failed", e);
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "图片存储失败，请稍后重试或移除图片");
        }
    }

    byte[] read(UUID key) {
        Path file = path(key);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
            throw new ResponseStatusException(NOT_FOUND, "图片不存在");
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "读取图片失败");
        }
    }

    void deleteAfterCommit(UUID key) {
        onCompletion(key, TransactionSynchronization.STATUS_COMMITTED);
    }

    private void onCompletion(UUID key, int when) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == when) remove(path(key));
            }
        });
    }

    private void remove(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Image cleanup failed for {}", file, e);
        }
    }

    @PreDestroy
    void close() {
        // Only touch this process's private demo directory. Persistent uploads outlive the process.
        if (!temporary) return;
        try (var entries = Files.newDirectoryStream(root, "*.jpg")) {
            entries.forEach(this::remove);
        } catch (IOException e) {
            log.warn("Demo cleanup failed", e);
        }
        remove(root);
    }
}
