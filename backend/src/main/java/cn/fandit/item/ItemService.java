
package cn.fandit.item;

import cn.fandit.file.ImageService;
import cn.fandit.user.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class ItemService {

    private final ItemMapper items;
    private final CurrentUser actor;
    private final ImageService images;

    public ItemService(
            ItemMapper items,
            CurrentUser actor,
            ImageService images
    ) {
        this.items = items;
        this.actor = actor;
        this.images = images;
    }

    public Item get(long id) {
        Item item = items.one(id);

        if (item == null) {
            throw new ResponseStatusException(NOT_FOUND, "物品不存在");
        }

        return item;
    }

    @Transactional
    public Item create(ItemDraft draft) {
        // 使用 JWT 登录身份创建物品
        items.insert(actor.id(), draft);

        long itemId = items.insertedId();

        // 将上传的图片绑定到新物品
        if (draft.imageId() != null) {
            images.attach(draft.imageId(), itemId);
        }

        return get(itemId);
    }
}
