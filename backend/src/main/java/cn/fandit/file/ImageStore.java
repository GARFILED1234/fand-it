package cn.fandit.file;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;

@Component
public class ImageStore {

    private final Path root;

    public ImageStore(
            @Value("${fandit.files.storage-dir:./uploads}")
            String directory
    ) {
        this.root = Paths.get(directory)
                .toAbsolutePath()
                .normalize();
    }

    public void write(String storageKey, byte[] content)
            throws IOException {

        Files.createDirectories(root);

        Path target = resolve(storageKey);

        Path temporary = Files.createTempFile(
                root,
                "upload-",
                ".tmp"
        );

        try {
            Files.write(temporary, content);

            try {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, target);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public byte[] read(String storageKey) throws IOException {
        return Files.readAllBytes(resolve(storageKey));
    }

    public void delete(String storageKey) throws IOException {
        Files.deleteIfExists(resolve(storageKey));
    }

    private Path resolve(String storageKey) {

        if (storageKey == null
                || !storageKey.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.jpg"
        )) {
            throw new IllegalArgumentException("非法图片存储键");
        }

        Path path = root.resolve(storageKey)
                .normalize();

        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("非法图片路径");
        }

        return path;
    }
}