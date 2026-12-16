package cn.fandit.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SafeFeatureSuggestionServiceTest {

    @Test
    void returnsSanitizedSuggestionWhenProviderSucceeds() {
        FeatureExtractor extractor = (image, mediaType) ->
                new FeatureExtractor.Suggestion(" 耳机 ", "白色", "有保护套", 1);

        var result = new SafeFeatureSuggestionService(extractor)
                .suggest(new byte[]{1, 2, 3}, "image/jpeg");

        assertTrue(result.isPresent());
        assertEquals("耳机", result.get().title());
    }

    @Test
    void returnsEmptyWhenProviderThrows() {
        FeatureExtractor extractor = (image, mediaType) -> {
            throw new IllegalStateException("provider unavailable");
        };

        var result = new SafeFeatureSuggestionService(extractor)
                .suggest(new byte[]{1}, "image/jpeg");

        assertTrue(result.isEmpty());
    }

    @Test
    void returnsEmptyForMissingInput() {
        FeatureExtractor extractor = (image, mediaType) ->
                new FeatureExtractor.Suggestion("耳机", null, null, 1);
        var service = new SafeFeatureSuggestionService(extractor);

        assertTrue(service.suggest(null, "image/jpeg").isEmpty());
        assertTrue(service.suggest(new byte[0], "image/jpeg").isEmpty());
        assertTrue(service.suggest(new byte[]{1}, " ").isEmpty());
    }
}
