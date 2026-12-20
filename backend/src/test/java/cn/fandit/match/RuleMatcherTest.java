package cn.fandit.match;

import cn.fandit.item.Item;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuleMatcherTest {
    private final RuleMatcher matcher = new RuleMatcher();

    private Item item(long id, long owner, String kind, String color,
                      int location, LocalDate date, String status) {
        return new Item(id, owner, kind, "测试物品", 1, location, color,
            "虚构测试描述", date, status, false);
    }
    @Test
    void sameColorLocationAndDateScoreOneHundred() {
        Item source = item(1, 1, "LOST", " 白色 ", 1,
                LocalDate.of(2026, 12, 10), "OPEN");
        Item candidate = item(2, 2, "FOUND", "白色", 1,
                LocalDate.of(2026, 12, 10), "OPEN");

        var results = matcher.rank(source, List.of(candidate));

        assertEquals(1, results.size());
        assertEquals(100, results.get(0).score());
        assertEquals(List.of("同类 +35", "同色 +25", "同地点 +25", "相隔 0 天 +15"),
                results.get(0).reasons());
    }


    @Test
    void sevenDaysDifferenceWithDifferentColorAndLocationScoresThirtySix() {
        Item source = item(1, 1, "LOST", "黑色", 1,
            LocalDate.of(2026, 12, 1), "OPEN");
        Item candidate = item(2, 2, "FOUND", "白色", 2,
            LocalDate.of(2026, 12, 8), "OPEN");

        var results = matcher.rank(source, List.of(candidate));

        assertEquals(1, results.size());
        assertEquals(36, results.get(0).score());
    }


    @Test
    void eightDaysDifferenceIsExcluded() {
        Item source = item(1, 1, "LOST", "白色", 1,
                LocalDate.of(2026, 12, 1), "OPEN");
        Item candidate = item(2, 2, "FOUND", "白色", 1,
                LocalDate.of(2026, 12, 9), "OPEN");

        assertTrue(matcher.rank(source, List.of(candidate)).isEmpty());
    }

    @Test
    void foundSourceUsesReverseDateDirection() {
        Item source = item(2, 2, "FOUND", "白色", 1,
                LocalDate.of(2026, 12, 8), "OPEN");
        Item candidate = item(1, 1, "LOST", "白色", 1,
                LocalDate.of(2026, 12, 1), "OPEN");

        var results = matcher.rank(source, List.of(candidate));

        assertEquals(1, results.size());
        assertEquals(86, results.get(0).score());
    }

    @Test
    void closedSourceHasNoRecommendations() {
        Item source = item(1, 1, "LOST", "白色", 1,
                LocalDate.of(2026, 12, 1), "RETURNED");
        Item candidate = item(2, 2, "FOUND", "白色", 1,
                LocalDate.of(2026, 12, 1), "OPEN");

        assertTrue(matcher.rank(source, List.of(candidate)).isEmpty());
    }

    @Test
    void sortingIsScoreDescendingThenIdAscending() {
        Item source = item(1, 1, "LOST", "白色", 1,
                LocalDate.of(2026, 12, 1), "OPEN");
        Item lowerId = item(3, 2, "FOUND", "白色", 1,
                LocalDate.of(2026, 12, 1), "OPEN");
        Item higherId = item(5, 3, "FOUND", "白色", 1,
                LocalDate.of(2026, 12, 1), "OPEN");
        Item lowerScore = item(2, 4, "FOUND", "黑色", 2,
                LocalDate.of(2026, 12, 1), "OPEN");

        var results = matcher.rank(source, List.of(higherId, lowerScore, lowerId));

        assertEquals(List.of(3L, 5L, 2L),
                results.stream().map(r -> r.item().id()).toList());
    }

    @Test
    void onlyTopFiveAreReturned() {
        Item source = item(1, 1, "LOST", "白色", 1,
                LocalDate.of(2026, 12, 1), "OPEN");
        List<Item> candidates = java.util.stream.LongStream.rangeClosed(2, 8)
                .mapToObj(id -> item(id, id, "FOUND", "白色", 1,
                        LocalDate.of(2026, 12, 1), "OPEN"))
                .toList();

        assertEquals(5, matcher.rank(source, candidates).size());
    }
}
