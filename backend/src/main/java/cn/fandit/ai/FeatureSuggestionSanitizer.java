package cn.fandit.ai;

import java.util.Optional;

/**
 * Normalizes untrusted model output before it can be shown as a user-editable suggestion.
 * This class does not publish an item and does not make any claim about item ownership.
 */
public final class FeatureSuggestionSanitizer {
    private static final int TITLE_MAX = 60;
    private static final int COLOR_MAX = 20;
    private static final int DESCRIPTION_MAX = 300;
    private static final int MIN_CATEGORY_ID = 1;
    private static final int MAX_CATEGORY_ID = 5;

    private FeatureSuggestionSanitizer() {}

    public static Optional<FeatureExtractor.Suggestion> sanitize(
            FeatureExtractor.Suggestion raw) {
        if (raw == null) {
            return Optional.empty();
        }

        String title = clean(raw.title(), TITLE_MAX);
        String color = clean(raw.color(), COLOR_MAX);
        String description = clean(raw.description(), DESCRIPTION_MAX);

        Integer categoryId = raw.categoryId() != null
                && raw.categoryId() >= MIN_CATEGORY_ID
                && raw.categoryId() <= MAX_CATEGORY_ID
                ? raw.categoryId() : null;

        if (title == null && color == null && description == null && categoryId == null) {
            return Optional.empty();
        }

        return Optional.of(new FeatureExtractor.Suggestion(
                title, color, description, categoryId));
    }

    private static String clean(String value, int maxLength) {
        if (value == null) {
            return null;
        }

        // Remove control characters; retain ordinary spaces and line breaks.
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