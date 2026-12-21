package cn.fandit.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FeatureSuggestionSanitizerTest {

    @Test
    void trimsFieldsAndKeepsPositiveCategory() {
        var result = FeatureSuggestionSanitizer.sanitize(
                new FeatureExtractor.Suggestion("  白色耳机  ", " 白色 ", " 有保护套 ", 1));

        assertTrue(result.isPresent());
        assertEquals("白色耳机", result.get().title());
        assertEquals("白色", result.get().color());
        assertEquals("有保护套", result.get().description());
        assertEquals(1, result.get().categoryId());
    }

    @Test
    void removesInvalidCategoryAndEmptyFields() {
        var result = FeatureSuggestionSanitizer.sanitize(
                new FeatureExtractor.Suggestion("  ", null, "\t", 0));

        assertTrue(result.isEmpty());
    }

    @Test
    void rejectsCategoryOutsideSupportedRange() {
        var tooLarge = FeatureSuggestionSanitizer.sanitize(
                new FeatureExtractor.Suggestion("耳机", null, null, 6));

        var negative = FeatureSuggestionSanitizer.sanitize(
                new FeatureExtractor.Suggestion("耳机", null, null, -1));

        assertTrue(tooLarge.isPresent());
        assertNull(tooLarge.get().categoryId());

        assertTrue(negative.isPresent());
        assertNull(negative.get().categoryId());
    }

    @Test
    void acceptsMaximumSupportedCategory() {
        var result = FeatureSuggestionSanitizer.sanitize(
                new FeatureExtractor.Suggestion("物品", null, null, 5));

        assertTrue(result.isPresent());
        assertEquals(5, result.get().categoryId());
    }

    @Test
    void rejectsNullSuggestion() {
        assertTrue(FeatureSuggestionSanitizer.sanitize(null).isEmpty());
    }

    @Test
    void limitsFieldLengthsToExistingItemContract() {
        var result = FeatureSuggestionSanitizer.sanitize(
                new FeatureExtractor.Suggestion("甲".repeat(80), "红".repeat(30),
                        "描".repeat(350), 2));

        assertTrue(result.isPresent());
        assertEquals(60, result.get().title().length());
        assertEquals(20, result.get().color().length());
        assertEquals(300, result.get().description().length());
    }

    @Test
    void removesControlCharacters() {
        var result = FeatureSuggestionSanitizer.sanitize(
                new FeatureExtractor.Suggestion("白色\u0000耳机", null, null, null));

        assertTrue(result.isPresent());
        assertEquals("白色耳机", result.get().title());
    }
}