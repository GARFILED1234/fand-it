package cn.fandit.item;

import cn.fandit.common.AuditLog;
import cn.fandit.file.ImageService;
import cn.fandit.user.CurrentUser;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/**
 * 物品服务（D1）。
 *
 * 编辑规则：
 * 1. 只有发布者本人可以改，他人一律 403；
 * 2. 只有 OPEN 状态可以改，进入 PENDING/APPROVED/RETURNED 后锁定，避免「改帖骗审核」；
 * 3. 条件更新（id + owner + status）保证并发下不会覆盖已开始认领的帖子；
 * 4. 每次修改写 operation_log，供后台追溯。
 */
@Service
public class ItemService {
    private final ItemMapper items;
    private final CurrentUser actor;
    private final ImageService images;
    private final AuditLog audit;

    public ItemService(ItemMapper items, CurrentUser actor, ImageService images, AuditLog audit) {
        this.items = items;
        this.actor = actor;
        this.images = images;
        this.audit = audit;
    }

    public Item get(long id) {
        Item item = items.one(id);
        if (item == null) throw new ResponseStatusException(NOT_FOUND, "物品不存在");
        return item;
    }

    @Transactional
    public Item create(ItemDraft draft) {
        items.insert(actor.id(), draft);
        long id = items.insertedId();
        if (draft.imageId() != null) images.attach(draft.imageId(), id);
        audit.write(actor.id(), "ITEM_CREATE", id);
        return get(id);
    }

    @Transactional
    public Item edit(long id, ItemEdit edit) {
        Item item = items.lockVisible(id);
        if (item == null) throw new ResponseStatusException(NOT_FOUND, "物品不存在");
        if (item.ownerId() != actor.id())
            throw new ResponseStatusException(FORBIDDEN, "只能修改自己发布的信息");
        if (!"OPEN".equals(item.status()))
            throw new ResponseStatusException(CONFLICT, "已有认领流程或已归还，不能修改");

        String title = edit.title() == null ? item.title() : edit.title().strip();
        String color = edit.color() == null ? item.color() : edit.color().strip();
        String description = edit.description() == null ? item.description() : edit.description().strip();
        int categoryId = edit.categoryId() == null ? item.categoryId() : edit.categoryId();
        int locationId = edit.locationId() == null ? item.locationId() : edit.locationId();
        LocalDate eventDate = edit.eventDate() == null ? item.eventDate() : edit.eventDate();

        if (title.isBlank() || color.isBlank() || description.isBlank())
            throw new ResponseStatusException(BAD_REQUEST, "标题、颜色和描述不能为空");

        int changed = items.updateOwn(id, actor.id(), title, categoryId, locationId, color, description, eventDate);
        if (changed != 1)
            throw new ResponseStatusException(CONFLICT, "信息已变化，请刷新后重试");
        audit.write(actor.id(), "ITEM_EDIT", id);
        return get(id);
    }
}