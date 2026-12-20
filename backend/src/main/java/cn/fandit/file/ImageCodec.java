package cn.fandit.file;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

final class ImageCodec {
    private static final int MAX_EDGE = 8192;
    private static final long MAX_PIXELS = 16_000_000;
    private static final int OUTPUT_EDGE = 1600;

    private ImageCodec() {}

    // Limit concurrent decode buffers, even when several users upload large photos.
    static synchronized byte[] normalize(MultipartFile file) {
        if (file.isEmpty()) throw new ResponseStatusException(BAD_REQUEST, "请选择非空图片");
        if (file.getSize() > 5L * 1024 * 1024)
            throw new ResponseStatusException(PAYLOAD_TOO_LARGE, "图片不能超过 5 MB");
        String name = file.getOriginalFilename();
        String extension = name == null ? "" : name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String format = switch (extension) {
            case "jpg", "jpeg" -> "jpeg";
            case "png", "webp" -> extension;
            default -> throw unsupported();
        };
        if (!("image/" + format).equalsIgnoreCase(file.getContentType())) throw unsupported();

        BufferedImage photo;
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(file.getBytes()))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw unsupported();
            var reader = readers.next();
            try {
                if (!format.equalsIgnoreCase(reader.getFormatName())) throw unsupported();
                reader.setInput(input, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_EDGE || height > MAX_EDGE
                        || (long) width * height > MAX_PIXELS)
                    throw new ResponseStatusException(PAYLOAD_TOO_LARGE, "图片尺寸过大，请缩小后重试");
                reader.addIIOReadWarningListener((source, warning) -> { throw invalid(); });
                photo = reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw invalid();
        }

        // Persist only freshly encoded pixels, without the source filename, EXIF or trailing data.
        double ratio = Math.min(1.0, (double) OUTPUT_EDGE / Math.max(photo.getWidth(), photo.getHeight()));
        int w = Math.max(1, (int) Math.round(photo.getWidth() * ratio));
        int h = Math.max(1, (int) Math.round(photo.getHeight() * ratio));
        var output = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(photo, 0, 0, w, h, Color.WHITE, null);
        } finally {
            g.dispose();
            photo.flush();
        }
        try (var encoded = new ByteArrayOutputStream()) {
            if (!ImageIO.write(output, "jpeg", encoded)) throw new IOException("JPEG encoder unavailable");
            return encoded.toByteArray();
        } catch (IOException e) {
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "图片处理失败，请稍后重试");
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(BAD_REQUEST, "图片损坏或无法解码");
    }

    private static ResponseStatusException unsupported() {
        return new ResponseStatusException(UNSUPPORTED_MEDIA_TYPE, "仅支持扩展名与内容一致的 JPG、PNG、WebP 图片");
    }
}
