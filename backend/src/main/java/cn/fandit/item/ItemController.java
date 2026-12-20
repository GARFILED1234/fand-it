package cn.fandit.item;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * 物品接口（D1）。
 *
 * GET  /api/items       分页检索，返回 {items,page,size,total,pages}
 * POST /api/items       发布
 * PATCH /api/items/{id} 仅本人、仅 OPEN 状态可编辑
 */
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
    @org.springframework.transaction.annotation.Transactional(readOnly=true)
    public ItemPage list(@RequestParam(defaultValue = "") String kind,
                         @RequestParam(defaultValue = "0") int category,
                         @RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "20") int size) {
        // 页码与页面大小做边界收敛，越界不报错，返回可继续翻页的结果
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        String keyword = q.trim();
        List<Item> rows = items.page(kind, category, keyword, safeSize, (long) (safePage - 1) * safeSize);
        int total = items.count(kind, category, keyword);
        return ItemPage.of(rows, safePage, safeSize, total);
    }

    @GetMapping("/items/{id}")
    public Item get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Item create(@RequestBody @Valid ItemDraft draft) {
        return service.create(draft);
    }

    @PatchMapping("/items/{id}")
    public Item edit(@PathVariable long id, @RequestBody @Valid ItemEdit edit) {
        return service.edit(id, edit);
    }
}