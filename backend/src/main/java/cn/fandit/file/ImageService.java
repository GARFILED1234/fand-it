package cn.fandit.file;

import cn.fandit.user.DemoIdentity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

@Service
public class ImageService {

    private static final long MAX_UPLOAD_SIZE =
            5L * 1024 * 1024;

    private static final int MAX_WIDTH = 6000;
    private static final int MAX_HEIGHT = 6000;
    private static final long MAX_PIXELS = 20_000_000L;

    private final ImageMapper images;
    private final ImageStore store;
    private final DemoIdentity actor;

    public ImageService(
            ImageMapper images,
            ImageStore store,
            DemoIdentity actor
    ) {
        this.images = images;
        this.store = store;
        this.actor = actor;
    }

    /**
     * 上传图片。
     * 服务端统一转换成 JPEG，再保存到本地磁盘。
     */
    @Transactional
    public UUID upload(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw badRequest("请选择图片");
        }

        if (file.getSize() > MAX_UPLOAD_SIZE) {
            throw badRequest("图片不能超过 5 MB");
        }

        byte[] original;

        try {
            original = file.getBytes();
        } catch (IOException ex) {
            throw badRequest("图片读取失败");
        }

        if (original.length == 0
                || original.length > MAX_UPLOAD_SIZE) {
            throw badRequest("图片大小不符合要求");
        }

        byte[] jpeg = normalizeJpeg(original);

        cleanupExpired();

        UUID id = UUID.randomUUID();

        String storageKey = id + ".jpg";

        long ownerId = actor.id();

        try {
            store.write(storageKey, jpeg);

            int inserted = images.insert(
                    id.toString(),
                    ownerId,
                    storageKey,
                    "image/jpeg",
                    LocalDateTime.now().plusHours(24)
            );

            if (inserted != 1) {
                throw new IllegalStateException("图片记录创建失败");
            }

            return id;

        } catch (Exception ex) {

            try {
                store.delete(storageKey);
            } catch (IOException ignored) {
                // 文件清理失败不覆盖原始异常。
            }

            if (ex instanceof ResponseStatusException responseException) {
                throw responseException;
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "图片保存失败"
            );
        }
    }

    /**
     * AI 读取图片。
     * 只允许读取当前用户尚未绑定物品的有效临时图片。
     */
    public byte[] readOwn(UUID id) {

        ImageFile image = images.temporary(
                id.toString(),
                actor.id()
        );

        if (image == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "图片不存在、已过期或不属于当前用户"
            );
        }

        try {
            return store.read(image.storageKey());
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "图片文件不存在"
            );
        }
    }

    /**
     * 删除当前用户的临时图片。
     * 已经绑定物品的图片不会被删除。
     */
    @Transactional
    public void deleteOwn(UUID id) {

        long ownerId = actor.id();

        ImageFile image = images.temporary(
                id.toString(),
                ownerId
        );

        if (image == null) {
            return;
        }

        int deleted = images.deleteTemporary(
                id.toString(),
                ownerId
        );

        if (deleted == 1) {
            try {
                store.delete(image.storageKey());
            } catch (IOException ignored) {
                // 后续过期清理可以处理残留文件。
            }
        }
    }

    /**
     * 将临时图片绑定到正式发布的物品。
     * 由 ItemService 的事务统一控制。
     */
    public void bindOwn(UUID id, long itemId) {

        int updated = images.bind(
                id.toString(),
                actor.id(),
                itemId
        );

        if (updated != 1) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "图片不存在、已过期或不属于当前用户"
            );
        }
    }

    /**
     * 删除已过期的临时图片记录和文件。
     */
    @Transactional
    public void cleanupExpired() {

        List<String> keys = images.expiredStorageKeys();

        images.deleteExpired();

        for (String key : keys) {
            try {
                store.delete(key);
            } catch (IOException ignored) {
                // 不影响其他图片。
            }
        }
    }

    /**
     * 校验图片格式和尺寸，统一转换为 JPEG。
     */
    private byte[] normalizeJpeg(byte[] input) {

        try (
                ImageInputStream inputStream =
                        ImageIO.createImageInputStream(
                                new ByteArrayInputStream(input)
                        )
        ) {

            if (inputStream == null) {
                throw badRequest("图片无法读取");
            }

            Iterator<ImageReader> readers =
                    ImageIO.getImageReaders(inputStream);

            if (!readers.hasNext()) {
                throw badRequest("仅支持 JPG 和 PNG 图片");
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(inputStream, true, true);

                String format = reader.getFormatName();

                if (!"JPEG".equalsIgnoreCase(format)
                        && !"JPG".equalsIgnoreCase(format)
                        && !"PNG".equalsIgnoreCase(format)) {
                    throw badRequest("仅支持 JPG 和 PNG 图片");
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width <= 0
                        || height <= 0
                        || width > MAX_WIDTH
                        || height > MAX_HEIGHT
                        || (long) width * height > MAX_PIXELS) {
                    throw badRequest("图片尺寸过大");
                }

                BufferedImage source = reader.read(0);

                if (source == null) {
                    throw badRequest("图片无法解码");
                }

                BufferedImage rgb = new BufferedImage(
                        width,
                        height,
                        BufferedImage.TYPE_INT_RGB
                );

                Graphics2D graphics = rgb.createGraphics();

                try {
                    graphics.setColor(Color.WHITE);
                    graphics.fillRect(0, 0, width, height);
                    graphics.drawImage(source, 0, 0, null);
                } finally {
                    graphics.dispose();
                }

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream();

                Iterator<ImageWriter> writers =
                        ImageIO.getImageWritersByFormatName("jpeg");

                if (!writers.hasNext()) {
                    throw new IllegalStateException(
                            "JPEG 编码器不可用"
                    );
                }

                ImageWriter writer = writers.next();

                try (
                        ImageOutputStream outputStream =
                                ImageIO.createImageOutputStream(output)
                ) {

                    writer.setOutput(outputStream);

                    ImageWriteParam parameters =
                            writer.getDefaultWriteParam();

                    if (parameters.canWriteCompressed()) {
                        parameters.setCompressionMode(
                                ImageWriteParam.MODE_EXPLICIT
                        );
                        parameters.setCompressionQuality(0.88f);
                    }

                    writer.write(
                            null,
                            new IIOImage(rgb, null, null),
                            parameters
                    );

                    outputStream.flush();

                } finally {
                    writer.dispose();
                }

                return output.toByteArray();

            } finally {
                reader.dispose();
            }

        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw badRequest("图片无法读取或格式不受支持");
        }
    }

    private static ResponseStatusException badRequest(
            String message
    ) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }
}
