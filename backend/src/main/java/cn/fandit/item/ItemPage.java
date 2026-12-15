package cn.fandit.item;

import java.util.List;

/**
 * 分页结果（D1）。
 *
 * JSON 形如：{"items":[...],"page":1,"size":20,"total":6,"pages":1}
 * 这是对原「直接返回数组」的破坏性变更，前端 Board.vue 与自动化测试需同步修改。
 */
public record ItemPage(List<Item> items, int page, int size, int total, int pages) {
    public static ItemPage of(List<Item> items, int page, int size, int total) {
        int pages = size <= 0 ? 0 : (total + size - 1) / size;
        return new ItemPage(items, page, size, total, pages);
    }
}