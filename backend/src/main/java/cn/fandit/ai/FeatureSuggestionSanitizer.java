
package cn.fandit.ai;

import java.util.Optional;

/**
 * 清理 AI 返回的内容，避免未经校验的结果进入发布表单。
 */
public final class FeatureSuggestionSanitizer {
    private static final int TITLE_MAX = 60;
    private static final int COLOR_MAX = 20;
    private static final int DESCRIPTION_MAX = 300;

    private FeatureSuggestionSanitizer() {}

    public static Optional<FeatureExtractor.Suggestion> sanitize(
            FeatureExtractor.Suggestion raw) {
        if (raw == null) {
            return Optional.empty();
        }

        String title = clean(raw.title(), TITLE_MAX);
        String color = clean(raw.color(), COLOR_MAX);
        String description = clean(raw.description(), DESCRIPTION_MAX);

        // 项目分类编号仅允许 1 到 5。
        Integer categoryId = raw.categoryId() != null
                && raw.categoryId() >= 1
                && raw.categoryId() <= 5
                ? raw.categoryId() : null;

        if (title == null && color == null
                && description == null && categoryId == null) {
            return Optional.empty();
        }

        return Optional.of(new FeatureExtractor.Suggestion(
                title, color, description, categoryId));
    }

    private static String clean(String value, int maxLength) {
        if (value == null) {
            return null;
        }

        // 删除控制字符，保留普通空格和换行。
        String normalized = value
                .replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "")
                .trim()
                .replaceAll("[\\t ]+", " ");

        if (normalized.isEmpty()) {
            return null;
        }

        if (normalized.length() > maxLength) {
            normalized = normalized.substring(0, maxLength).trim();
        }

        return normalized.isEmpty() ? null : normalized;
    }
}
