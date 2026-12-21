
package cn.fandit.item;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ItemController {

    private final ItemMapper items;
    private final ItemService service;
    private final ItemImageService itemImages;

    public ItemController(
        ItemMapper items,
        ItemService service,
        ItemImageService itemImages
    ) {
        this.items = items;
        this.service = service;
        this.itemImages = itemImages;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
            "status", "UP",
            "identity", "demo",
            "matcher", "rules"
        );
    }

    @GetMapping("/items")
    public List<Item> list(
        @RequestParam(defaultValue = "") String kind,
        @RequestParam(defaultValue = "0") int category,
        @RequestParam(defaultValue = "") String q
    ) {
        return items.list(kind, category, q.trim());
    }

    @GetMapping("/items/{id}")
    public Item get(@PathVariable long id) {
        return service.get(id);
    }

    /**
     * 获取已经绑定到物品的图片。
     */
    @GetMapping("/items/{id}/image")
    public ResponseEntity<byte[]> image(
        @PathVariable long id
    ) {
        byte[] content = itemImages.read(id);

        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_JPEG)
            .contentLength(content.length)
            .cacheControl(
                CacheControl.maxAge(Duration.ofMinutes(5))
                    .cachePublic()
            )
            .body(content);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Item create(
        @RequestBody @Valid ItemDraft draft
    ) {
        return service.create(draft);
    }
}
