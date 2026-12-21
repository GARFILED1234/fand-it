package cn.fandit.match;

import cn.fandit.item.Item;
import cn.fandit.item.ItemMapper;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fandit_match_concurrency_test;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("demo")
class MatchAlertsConcurrencyTest {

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
    void concurrentNotificationsDoNotCreateDuplicateRecordsOrMessages()
            throws Exception {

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

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> first = executor.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("等待并发启动超时");
                }
                alerts.notifyOwners(source);
                return null;
            });

            Future<?> second = executor.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("等待并发启动超时");
                }
                alerts.notifyOwners(source);
                return null;
            });

            assertTrue(
                ready.await(10, TimeUnit.SECONDS),
                "两个线程都应准备就绪"
            );

            start.countDown();

            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);

        } finally {
            executor.shutdownNow();
            assertTrue(
                executor.awaitTermination(10, TimeUnit.SECONDS),
                "并发测试线程应正常结束"
            );
        }

        assertEquals(
            recordsBefore + 1,
            count("SELECT COUNT(*) FROM match_record WHERE lost_id = 1 AND found_id = 2"),
            "同一对物品只能产生一条匹配记录"
        );

        assertEquals(
            firstMessageBefore + 1,
            count("""
                SELECT COUNT(*) FROM message
                WHERE recipient_id = 1 AND item_id = 2
                  AND body LIKE '可能匹配%'
                """),
            "物品所有者 1 只能收到一条匹配通知"
        );

        assertEquals(
            secondMessageBefore + 1,
            count("""
                SELECT COUNT(*) FROM message
                WHERE recipient_id = 2 AND item_id = 1
                  AND body LIKE '可能匹配%'
                """),
            "物品所有者 2 只能收到一条匹配通知"
        );
    }
}