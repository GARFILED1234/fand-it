package cn.fandit.file;

import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
public class ImageController {
    private final ImageService images;

    public ImageController(ImageService images) { this.images = images; }

    @PostMapping(value="/files/upload", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(CREATED)
    public ImageService.Upload upload(@RequestParam("file") List<MultipartFile> files) {
        if (files.size() != 1) throw new ResponseStatusException(BAD_REQUEST, "请选择一张图片");
        return images.upload(ImageCodec.normalize(files.get(0)));
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<byte[]> read(@PathVariable UUID id) {
        return jpeg(images.readOwn(id));
    }

    @DeleteMapping("/files/{id}")
    @ResponseStatus(NO_CONTENT)
    public void discard(@PathVariable UUID id) {
        images.discard(id);
    }

    @GetMapping("/items/{id}/image")
    public ResponseEntity<byte[]> published(@PathVariable long id) {
        return jpeg(images.published(id));
    }

    private ResponseEntity<byte[]> jpeg(byte[] bytes) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore())
                .body(bytes);
    }
}
