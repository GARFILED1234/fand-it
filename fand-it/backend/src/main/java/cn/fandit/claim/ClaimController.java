package cn.fandit.claim;

import cn.fandit.item.*;
import cn.fandit.message.Inbox;
import cn.fandit.user.DemoIdentity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/items/{id}/claim")
public class ClaimController {
    private final ItemService service;
    private final ItemMapper items;
    private final DemoIdentity actor;
    private final JdbcTemplate db;
    private final Inbox inbox;

    public ClaimController(ItemService service, ItemMapper items, DemoIdentity actor, JdbcTemplate db, Inbox inbox) {
        this.service = service;
        this.items = items;
        this.actor = actor;
        this.db = db;
        this.inbox = inbox;
    }

    public record Command(@NotNull @Pattern(regexp="APPLY|APPROVE|REJECT|RETURN") String action,
                          @Size(max=300) String proof, Long claimId) {}
    public record Claim(long id, long applicantId, String proof, String status) {}

    @GetMapping
    public Claim current(@PathVariable long id) {
        Item item = service.get(id);
        long user = actor.id();
        return db.query("""
                SELECT id, applicant_id, proof, status FROM claim WHERE item_id=?
                AND status IN ('PENDING','APPROVED') AND (applicant_id=? OR ?=?) ORDER BY id DESC LIMIT 1
                """, (r,n) -> new Claim(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4)),
                id,user,user,item.ownerId()).stream().findFirst().orElse(null);
    }

    @PostMapping
    @Transactional
    public Item change(@PathVariable long id, @Valid @RequestBody Command command) {
        Item item = service.get(id);
        long user = actor.id();
        if (!item.kind().equals("FOUND")) throw new ResponseStatusException(BAD_REQUEST,"仅招领帖可申请");
        if (command.action().equals("APPLY")) {
            if (item.ownerId() == user) throw new ResponseStatusException(FORBIDDEN,"不能认领自己发布的物品");
            if (command.proof() == null || command.proof().isBlank())
                throw new ResponseStatusException(BAD_REQUEST,"请填写特征证明");
            move(id,"OPEN","PENDING");
            db.update("INSERT INTO claim(item_id,applicant_id,proof) VALUES(?,?,?)", id,user,command.proof());
            inbox.send(item.ownerId(),id,item.title() + " · 收到认领申请");
        } else {
            if (item.ownerId() != user) throw new ResponseStatusException(FORBIDDEN,"仅拾取者可操作");
            Claim claim = current(id);
            if (claim == null || command.claimId() == null || claim.id() != command.claimId()) throw conflict();
            boolean reject = command.action().equals("REJECT");
            boolean complete = command.action().equals("RETURN");
            String expected = complete ? "APPROVED" : "PENDING";
            String next = reject ? "OPEN" : complete ? "RETURNED" : "APPROVED";
            move(id, expected, next);
            if (db.update("UPDATE claim SET status=? WHERE id=? AND status=?",
                    reject ? "REJECTED" : next, claim.id(),expected) != 1) throw conflict();
            inbox.send(claim.applicantId(),id,item.title() + (reject ? " · 申请未通过" :
                    complete ? " · 已归还" : " · 申请通过，请线下交接"));
        }
        return service.get(id);
    }

    private void move(long id, String from, String to) {
        if (items.transition(id,from,to) != 1) throw conflict();
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(CONFLICT,"申请已变化，请刷新物品详情");
    }
}
