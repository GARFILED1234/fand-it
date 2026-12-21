package cn.fandit.match;

import cn.fandit.item.Item;
import cn.fandit.item.ItemMapper;
import cn.fandit.item.ItemService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
public class MatchController {

    private final ItemService items;
    private final ItemMapper mapper;
    private final RuleMatcher matcher;

    public MatchController(
        ItemService items,
        ItemMapper mapper,
        RuleMatcher matcher
    ) {
        this.items = items;
        this.mapper = mapper;
        this.matcher = matcher;
    }

    @GetMapping("/api/items/{id}/matches")
    public List<RuleMatcher.Result> matches(@PathVariable long id) {
        Item source = items.get(id);
        return matcher.rank(source, mapper.candidates(source));
    }
}