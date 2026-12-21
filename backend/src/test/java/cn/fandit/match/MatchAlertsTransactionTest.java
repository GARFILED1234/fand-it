package cn.fandit.match;

import cn.fandit.item.Item;
import cn.fandit.item.ItemMapper;
import cn.fandit.message.Inbox;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fandit_match_transaction_test;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("demo")
class MatchAlertsTransactionTest {

    @Autowired
    MatchAlerts alerts;

    @Autowired
    ItemMapper items;

    @Autowired
    JdbcTemplate db;

    @SpyBean
    Inbox inbox;

    private int count(String sql, Object... args) {
        return db.queryForObject(sql, Integer.class, args);
    }

    @Test
    void messageFailureRollsBackMatchRecordAndEarlierMessage() {
        Item source = items.one(1);
        assertNotNull(source);

        int recordsBefore = count(
            "SELECT COUNT(*) FROM match_record WHERE lost_id = 1 AND found_id = 2"
        );

        int firstMessageBefore = count("""
            SELECT COUNT(*) FROM message
            WHERE recipient_id = 1 AND item_id = 2
              AND body LIKE '可能匹配%'
            """);

        int secondMessageBefore = count("""
            SELECT COUNT(*) FROM message
            WHERE recipient_id = 2 AND item_id = 1
              AND body LIKE '可能匹配%'
            """);

        AtomicInteger calls = new AtomicInteger();

        // 第一次发送真实写入；第二次发送模拟数据库写入失败。
        doAnswer(invocation -> {
            if (calls.incrementAndGet() == 2) {
                throw new IllegalStateException("模拟第二条消息写入失败");
            }
            return invocation.callRealMethod();
        }).when(inbox).send(anyLong(), anyLong(), anyString());

        assertThrows(
            IllegalStateException.class,
            () -> alerts.notifyOwners(source)
        );

        assertEquals(2, calls.get(), "应当执行到第二次消息发送");

        // 方法事务结束后再查询，确认所有本次写入都已回滚。
        assertEquals(
            recordsBefore,
            count("SELECT COUNT(*) FROM match_record WHERE lost_id = 1 AND found_id = 2"),
            "匹配记录不应残留"
        );

        assertEquals(
            firstMessageBefore,
            count("""
                SELECT COUNT(*) FROM message
                WHERE recipient_id = 1 AND item_id = 2
                  AND body LIKE '可能匹配%'
                """),
            "第一条已经执行的消息也应回滚"
        );

        assertEquals(
            secondMessageBefore,
            count("""
                SELECT COUNT(*) FROM message
                WHERE recipient_id = 2 AND item_id = 1
                  AND body LIKE '可能匹配%'
                """),
            "第二条失败消息不应残留"
        );
    }
}