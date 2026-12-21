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
    private final MatchRecordService records;

    public MatchController(
        ItemService items,
        ItemMapper mapper,
        RuleMatcher matcher,
        MatchRecordService records
    ) {
        this.items = items;
        this.mapper = mapper;
        this.matcher = matcher;
        this.records = records;
    }

    @GetMapping("/api/items/{id}/matches")
    public List<RuleMatcher.Result> matches(@PathVariable long id) {
        Item source = items.get(id);

        List<RuleMatcher.Result> results =
            matcher.rank(source, mapper.candidates(source));

        // 查询匹配结果后，持久化匹配记录
        records.save(source, results);

        return results;
    }
}
