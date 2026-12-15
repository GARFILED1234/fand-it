package cn.fandit.admin;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端统计（D3）。
 *
 * 口径（对应 FR19 / 13-详细需求分析）：
 * - 发布量按 kind 分别计数；
 * - 已归还量只统计 FOUND 且 RETURNED 的帖子；
 * - 申请量按状态计数（含 RETURNED 的历史申请），只返回数量，不返回证明原文；
 * - 空数据返回 0，前端显示 0 而不是空白。
 *
 * 权限：SecurityConfig 已限制 /api/admin/** 仅 ADMIN。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminStatsController {
    private final JdbcTemplate db;

    public AdminStatsController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        int lost = count("SELECT COUNT(*) FROM item WHERE kind='LOST'");
        int found = count("SELECT COUNT(*) FROM item WHERE kind='FOUND'");
        int returnedItems = count("SELECT COUNT(*) FROM item WHERE kind='FOUND' AND status='RETURNED'");

        int pending = claimCount("PENDING");
        int approved = claimCount("APPROVED");
        int rejected = claimCount("REJECTED");
        int returnedClaims = claimCount("RETURNED");

        Map<String, Integer> items = new LinkedHashMap<>();
        items.put("LOST", lost);
        items.put("FOUND", found);
        items.put("total", lost + found);
        items.put("returned", returnedItems);

        Map<String, Integer> claims = new LinkedHashMap<>();
        claims.put("pending", pending);
        claims.put("approved", approved);
        claims.put("rejected", rejected);
        claims.put("returned", returnedClaims);
        claims.put("total", pending + approved + rejected + returnedClaims);

        Map<String, Integer> users = new LinkedHashMap<>();
        users.put("total", count("SELECT COUNT(*) FROM app_user"));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", items);
        body.put("claims", claims);
        body.put("users", users);
        return body;
    }

    private int count(String sql) {
        Integer value = db.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private int claimCount(String status) {
        Integer value = db.queryForObject("SELECT COUNT(*) FROM claim WHERE status=?", Integer.class, status);
        return value == null ? 0 : value;
    }
}