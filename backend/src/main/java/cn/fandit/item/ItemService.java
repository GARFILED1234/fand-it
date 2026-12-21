package cn.fandit.item;

import cn.fandit.file.ImageService;
import cn.fandit.user.DemoIdentity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class ItemService {

    private final ItemMapper items;
    private final DemoIdentity actor;
    private final ImageService images;

    public ItemService(
            ItemMapper items,
            DemoIdentity actor,
            ImageService images
    ) {
        this.items = items;
        this.actor = actor;
        this.images = images;
    }

    public Item get(long id) {

        Item item = items.one(id);

        if (item == null) {
            throw new ResponseStatusException(
                    NOT_FOUND,
                    "物品不存在"
            );
        }

        return item;
    }

    /**
     * 创建物品并绑定可选图片。
     * 物品创建和图片绑定共享同一事务。
     */
    @Transactional
    public Item create(ItemDraft draft) {

        ItemInsert command = new ItemInsert(
                actor.id(),
                draft
        );

        int inserted = items.insert(command);

        if (inserted != 1
                || command.getId() == null
                || command.getId() <= 0) {
            throw new ResponseStatusException(
                    INTERNAL_SERVER_ERROR,
                    "物品创建失败"
            );
        }

        long itemId = command.getId();

        if (draft.imageId() != null) {
            images.bindOwn(
                    draft.imageId(),
                    itemId
            );
        }

        return get(itemId);
    }
}