package cn.fandit.item;

import cn.fandit.match.RuleMatcher;
import cn.fandit.message.Inbox;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;

@Service
public class MatchAlerts {
    private final ItemMapper items;
    private final RuleMatcher matcher;
    private final Inbox inbox;
    private final JdbcTemplate db;

    public MatchAlerts(ItemMapper items, RuleMatcher matcher, Inbox inbox, JdbcTemplate db) {
        this.items=items;
        this.matcher=matcher;
        this.inbox=inbox;
        this.db=db;
    }

    // The unique pair and both notifications commit in the same transaction.
    @Transactional
    public void notifyOwners(Item source) {
        for (var result: matcher.rank(source,items.candidates(source))) {
            if (result.score()<80) continue;
            Item other=result.item();
            Item lost="LOST".equals(source.kind())?source:other;
            Item found=lost==source?other:source;
            try {
                db.update("INSERT INTO match_record(lost_id,found_id,score,reasons) VALUES(?,?,?,?)",
                    lost.id(),found.id(),result.score(),String.join(" ",result.reasons()));
            } catch (DuplicateKeyException duplicate) { continue; }
            String prefix="可能匹配 · "+result.score()+" 分 · ";
            inbox.send(lost.ownerId(),found.id(),prefix+found.title());
            inbox.send(found.ownerId(),lost.id(),prefix+lost.title());
        }
    }
}
