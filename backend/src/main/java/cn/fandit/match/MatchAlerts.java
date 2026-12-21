package cn.fandit.match;

import cn.fandit.item.Item;
import cn.fandit.item.ItemMapper;
import cn.fandit.message.Inbox;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchAlerts {

    private final ItemMapper items;
    private final RuleMatcher matcher;
    private final Inbox inbox;
    private final JdbcTemplate db;

    public MatchAlerts(
        ItemMapper items,
        RuleMatcher matcher,
        Inbox inbox,
        JdbcTemplate db
    ) {
        this.items = items;
        this.matcher = matcher;
        this.inbox = inbox;
        this.db = db;
    }

    /**
     * 新物品发布后检查匹配。
     * 只提醒分数达到 80 分的候选。
     * match_record 联合主键保证同一对物品只通知一次。
     */
    @Transactional
    public void notifyOwners(Item source) {
        for (RuleMatcher.Result result :
                matcher.rank(source, items.candidates(source))) {

            if (result.score() < 80) {
                continue;
            }

            Item other = result.item();

            Item lost = "LOST".equals(source.kind()) ? source : other;
            Item found = lost == source ? other : source;

            try {
                db.update("""
                    INSERT INTO match_record (
                        lost_id,
                        found_id,
                        score,
                        reasons
                    )
                    VALUES (?, ?, ?, ?)
                    """,
                    lost.id(),
                    found.id(),
                    result.score(),
                    String.join("；", result.reasons())
                );
            } catch (DuplicateKeyException duplicate) {
                // 已处理过这一对物品，不重复发送通知
                continue;
            }

            String prefix = "可能匹配 · " + result.score() + " 分 · ";

            // 失主收到招领物品提醒
            inbox.send(
                lost.ownerId(),
                found.id(),
                prefix + found.title()
            );

            // 拾取者收到失物信息提醒
            inbox.send(
                found.ownerId(),
                lost.id(),
                prefix + lost.title()
            );
        }
    }
}