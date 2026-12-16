package cn.fandit.item;

import cn.fandit.user.DemoIdentity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class ItemService {
    private final MatchAlerts alerts;
    private final ItemMapper items;
    private final DemoIdentity actor;

    public ItemService(ItemMapper items, DemoIdentity actor, MatchAlerts alerts) {
        this.alerts=alerts;
        this.items = items;
        this.actor = actor;
    }

    public Item get(long id) {
        Item item = items.one(id);
        if (item == null) throw new ResponseStatusException(NOT_FOUND,"物品不存在");
        return item;
    }

    @Transactional
    public Item create(ItemDraft draft) {
        items.insert(actor.id(), draft);
        Item created=get(items.insertedId());
        alerts.notifyOwners(created);
        return created;
    }
}
