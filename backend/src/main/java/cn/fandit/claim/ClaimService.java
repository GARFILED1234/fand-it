package cn.fandit.claim;

import cn.fandit.common.AuditLog;
import cn.fandit.item.Item;
import cn.fandit.item.ItemMapper;
import cn.fandit.item.ItemService;
import cn.fandit.message.Inbox;
import cn.fandit.user.CurrentUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/**
 * 认领服务（D2）—— 把原先写在 ClaimController 里的状态流转、写库和通知收进事务边界。
 *
 * 事务边界：
 *   物品状态条件更新 → 申请状态更新 → 站内消息 → 审计日志，四步同一事务；
 *   任一步抛异常（包括消息写库失败）全部回滚，不会出现「物品已通过但申请仍待审核」。
 *
 * 并发控制：
 *   所有状态变更都走 UPDATE ... WHERE id=? AND status=?，受影响行数不为 1 即 409；
 *   审批还要求 claimId 与当前活动申请一致，旧页面不能通过新申请。
 */
@Service
public class ClaimService {
    public record Claim(long id, long applicantId, String proof, String status) {}

    private final ItemMapper items;
    private final ItemService itemService;
    private final CurrentUser actor;
    private final Inbox inbox;
    private final AuditLog audit;
    private final JdbcTemplate db;

    public ClaimService(ItemMapper items, ItemService itemService, CurrentUser actor,
                        Inbox inbox, AuditLog audit, JdbcTemplate db) {
        this.items = items;
        this.itemService = itemService;
        this.actor = actor;
        this.inbox = inbox;
        this.audit = audit;
        this.db = db;
    }

    public record Task(long id, long itemId, String title, String status, java.time.Instant time) {}

    public java.util.List<Task> history(boolean pending) {
        String scope = pending ? "i.owner_id=? AND c.status IN ('PENDING','APPROVED')" : "c.applicant_id=?";
        return db.query("""
                SELECT c.id,i.id,CASE WHEN i.status!='HIDDEN' THEN i.title END,c.status,c.created_at
                FROM claim c JOIN item i ON c.item_id=i.id
                WHERE
                """ + scope + " ORDER BY c.id DESC",
                (r,n) -> new Task(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),
                        r.getTimestamp(5).toInstant()), actor.id());
    }

    /** 当前活动申请：申请人本人或物品发布者可读，其他登录用户返回 null。 */
    public Claim current(long itemId) {
        Item item = itemService.get(itemId);
        long user = actor.id();
        return db.query("""
                SELECT id, applicant_id, proof, status FROM claim WHERE item_id=?
                AND status IN ('PENDING','APPROVED') AND (applicant_id=? OR ?=?) ORDER BY id DESC LIMIT 1
                """, (r, n) -> new Claim(r.getLong(1), r.getLong(2), r.getString(3), r.getString(4)),
                itemId, user, user, item.ownerId()).stream().findFirst().orElse(null);
    }

    @Transactional
    public Item apply(long itemId, String proof) {
        Item item = itemService.get(itemId);
        long user = actor.id();
        if (!"FOUND".equals(item.kind()))
            throw new ResponseStatusException(BAD_REQUEST, "仅招领帖可申请");
        if (item.ownerId() == user)
            throw new ResponseStatusException(FORBIDDEN, "不能认领自己发布的物品");
        if (proof == null || proof.isBlank())
            throw new ResponseStatusException(BAD_REQUEST, "请填写特征证明");
        if (proof.length() > 300)
            throw new ResponseStatusException(BAD_REQUEST, "证明最多 300 字");
        // 防御历史脏数据：同一物品存在活动申请时不再受理
        if (items.activeClaims(itemId) > 0) throw conflict();

        move(itemId, "OPEN", "PENDING");
        db.update("INSERT INTO claim(item_id,applicant_id,proof) VALUES(?,?,?)", itemId, user, proof.strip());
        long claimId = db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        inbox.send(item.ownerId(), itemId, item.title() + " · 收到认领申请");
        audit.write(user, "CLAIM_APPLY", claimId);
        return itemService.get(itemId);
    }

    @Transactional
    public Item approve(long itemId, long claimId) {
        Item item = ownerItem(itemId);
        Claim claim = requireClaim(itemId, claimId, "PENDING");
        move(itemId, "PENDING", "APPROVED");
        if (db.update("UPDATE claim SET status='APPROVED' WHERE id=? AND status='PENDING'", claim.id()) != 1)
            throw conflict();
        inbox.send(claim.applicantId(), itemId, item.title() + " · 申请通过，请线下交接");
        audit.write(actor.id(), "CLAIM_APPROVE", claim.id());
        return itemService.get(itemId);
    }

    @Transactional
    public Item reject(long itemId, long claimId) {
        Item item = ownerItem(itemId);
        Claim claim = requireClaim(itemId, claimId, "PENDING");
        move(itemId, "PENDING", "OPEN");
        if (db.update("UPDATE claim SET status='REJECTED' WHERE id=? AND status='PENDING'", claim.id()) != 1)
            throw conflict();
        inbox.send(claim.applicantId(), itemId, item.title() + " · 申请未通过");
        audit.write(actor.id(), "CLAIM_REJECT", claim.id());
        return itemService.get(itemId);
    }

    @Transactional
    public Item handOver(long itemId, long claimId) {
        Item item = ownerItem(itemId);
        Claim claim = requireClaim(itemId, claimId, "APPROVED");
        move(itemId, "APPROVED", "RETURNED");
        if (db.update("UPDATE claim SET status='RETURNED' WHERE id=? AND status='APPROVED'", claim.id()) != 1)
            throw conflict();
        inbox.send(claim.applicantId(), itemId, item.title() + " · 已归还");
        audit.write(actor.id(), "CLAIM_RETURN", claim.id());
        return itemService.get(itemId);
    }

    private Item ownerItem(long itemId) {
        Item item = itemService.get(itemId);
        if ("LOST".equals(item.kind()))
            throw new ResponseStatusException(BAD_REQUEST, "仅招领帖可审核");
        if (item.ownerId() != actor.id())
            throw new ResponseStatusException(FORBIDDEN, "仅拾取者可操作");
        return item;
    }

    private Claim requireClaim(long itemId, long claimId, String expected) {
        Claim claim = current(itemId);
        if (claim == null || claim.id() != claimId || !expected.equals(claim.status())) throw conflict();
        return claim;
    }

    private void move(long itemId, String from, String to) {
        if (items.transition(itemId, from, to) != 1) throw conflict();
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(CONFLICT, "申请已变化，请刷新物品详情");
    }
}