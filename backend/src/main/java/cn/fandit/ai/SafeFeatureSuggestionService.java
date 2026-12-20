package cn.fandit.ai;

import java.util.Optional;

/**
 * Failure-isolating facade for the feature extractor.
 *
 * A provider failure must never block the normal, manual item-publishing flow.
 * The caller should display a returned suggestion as editable text, not auto-submit it.
 */
public final class SafeFeatureSuggestionService {
    private final FeatureExtractor extractor;

    public SafeFeatureSuggestionService(FeatureExtractor extractor) {
        this.extractor = extractor;
    }

    public Optional<FeatureExtractor.Suggestion> suggest(byte[] image, String mediaType) {
        if (extractor == null || image == null || image.length == 0
                || mediaType == null || mediaType.isBlank()) {
            return Optional.empty();
        }

        try {
            return FeatureSuggestionSanitizer.sanitize(extractor.suggest(image, mediaType));
        } catch (RuntimeException ignored) {
            // Deliberately do not log image bytes, provider payloads, or user data.
            return Optional.empty();
        }
    }
}
