package cn.fandit.item;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * 编辑请求（D1）。
 *
 * 字段为 null 表示不修改该字段；空字符串由服务层拒绝。
 * 只允许修改展示字段，方向 kind 与归属人 owner 不可改。
 */
public record ItemEdit(
        @Size(min = 1, max = 60) String title,
        @Min(1) @Max(5) Integer categoryId,
        @Min(1) @Max(6) Integer locationId,
        @Size(min = 1, max = 20) String color,
        @Size(min = 1, max = 300) String description,
        @PastOrPresent LocalDate eventDate) {
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectExtra(String key, Object value) {
        throw new IllegalArgumentException("不支持修改该字段");
    }

    @jakarta.validation.constraints.AssertTrue
    public boolean isNonEmpty() {
        return title != null || color != null || description != null ||
                categoryId != null || locationId != null || eventDate != null;
    }
}
