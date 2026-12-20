package cn.fandit.item;

import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api")
public class ItemController {
    private final ItemMapper items;
    private final ItemService service;
    public ItemController(ItemMapper items, ItemService service) {
        this.items = items;
        this.service = service;
    }

    @org.springframework.beans.factory.annotation.Value("${fandit.ai.deepseek.enabled:false}")
    private boolean visionEnabled;

    @GetMapping("/health")
    public Map<String,String> health() {
        return Map.of("status","UP","identity","jwt","matcher","rules","vision",visionEnabled ? "deepseek" : "off");
    }

    @GetMapping("/items")
    public List<Item> list(@RequestParam(defaultValue="") String kind,
                           @RequestParam(defaultValue="0") int category,
                           @RequestParam(defaultValue="") String q) {
        return items.list(kind, category, q.trim());
    }

    @GetMapping("/items/{id}")
    public Item get(@PathVariable long id) { return service.get(id); }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Item create(@RequestBody @Valid ItemDraft draft) { return service.create(draft); }
}
