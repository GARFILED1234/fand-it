package cn.fandit.ai;

/** E: implement a provider adapter only after consent and redaction are in place. */
public interface FeatureExtractor {
    record Suggestion(String title, String color, String description, Integer categoryId) {}
    Suggestion suggest(byte[] image, String mediaType);
}
