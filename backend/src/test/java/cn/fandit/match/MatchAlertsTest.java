package cn.fandit.match;

import cn.fandit.item.Item;
import cn.fandit.item.ItemMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fandit_match_test;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Transactional
class MatchAlertsTest {

    @Autowired
    MatchAlerts alerts;

    @Autowired
    ItemMapper items;

    @Autowired
    JdbcTemplate db;

    private int count(String sql, Object... args) {
        return db.queryForObject(sql, Integer.class, args);
    }

    @Test
    void successfulMatchNotifiesBothOwnersOnlyOnce() {
        // 种子数据：物品 1 是失物，物品 2 是招领物，匹配分数 100。
        Item source = items.one(1);

        assertNotNull(source);

        alerts.notifyOwners(source);

        // 同一对物品只生成一条匹配记录。
        assertEquals(1, count(
            "SELECT COUNT(*) FROM match_record WHERE lost_id = 1 AND found_id = 2"
        ));

        // 失主收到招领物品通知。
        assertEquals(1, count(
            """
            SELECT COUNT(*) FROM message
            WHERE recipient_id = 1 AND item_id = 2
              AND body LIKE '可能匹配%'
            """
        ));

        // 拾取者收到失物通知。
        assertEquals(1, count(
            """
            SELECT COUNT(*) FROM message
            WHERE recipient_id = 2 AND item_id = 1
              AND body LIKE '可能匹配%'
            """
        ));

        // 再次处理同一物品，不应重复记录或发送通知。
        alerts.notifyOwners(source);

        assertEquals(1, count(
            "SELECT COUNT(*) FROM match_record WHERE lost_id = 1 AND found_id = 2"
        ));

        assertEquals(1, count(
            """
            SELECT COUNT(*) FROM message
            WHERE recipient_id = 1 AND item_id = 2
              AND body LIKE '可能匹配%'
            """
        ));

        assertEquals(1, count(
            """
            SELECT COUNT(*) FROM message
            WHERE recipient_id = 2 AND item_id = 1
              AND body LIKE '可能匹配%'
            """
        ));
    }

    @Test
    void lowScoreAndSameOwnerCandidatesAreNotNotified() {
        Item source = items.one(1);
        assertNotNull(source);

        // 插入一个不同发布者、相反类型、同类别的低分候选。
        db.update("""
            INSERT INTO item (
                owner_id, kind, title, category_id, location_id,
                color, description, event_date
            )
            VALUES (
                3, 'FOUND', '低分测试招领物', 1, 2,
                '黑色', '低分测试描述', '2026-12-17'
            )
            """);

        Long lowScoreId = db.queryForObject(
            "SELECT id FROM item WHERE title = '低分测试招领物'",
            Long.class
        );

        assertNotNull(lowScoreId);

        // 插入同一发布者的候选，应被 ItemMapper 排除。
        db.update("""
            INSERT INTO item (
                owner_id, kind, title, category_id, location_id,
                color, description, event_date
            )
            VALUES (
                1, 'FOUND', '同发布者测试招领物', 1, 1,
                '白色', '同发布者测试描述', '2026-12-10'
            )
            """);

        Long sameOwnerId = db.queryForObject(
            "SELECT id FROM item WHERE title = '同发布者测试招领物'",
            Long.class
        );

        assertNotNull(sameOwnerId);

        alerts.notifyOwners(source);

        // 低分候选不能生成匹配记录。
        assertEquals(0, count(
            "SELECT COUNT(*) FROM match_record WHERE lost_id = 1 AND found_id = ?",
            lowScoreId
        ));

        // 低分候选的发布者不能收到匹配通知。
        assertEquals(0, count(
            """
            SELECT COUNT(*) FROM message
            WHERE recipient_id = 3 AND item_id = 1
              AND body LIKE '可能匹配%'
            """
        ));

        // 同一发布者的物品不能参与匹配。
        assertEquals(0, count(
            """
            SELECT COUNT(*) FROM match_record
            WHERE lost_id = 1 AND found_id = ?
            """,
            sameOwnerId
        ));
    }
}