
package cn.fandit.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.Base64;

@Component
public class DeepSeekFeatureExtractor implements FeatureExtractor {

    private static final String API_URL =
            "https://api.deepseek.com/chat/completions";

    private static final String MODEL = "deepseek-flash";

    private static final Duration TIMEOUT = Duration.ofSeconds(12);

    private static final Set<String> SUPPORTED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    private final ObjectMapper mapper;
    private final HttpClient client;
    private final String apiKey;

    public DeepSeekFeatureExtractor(
            ObjectMapper mapper,
            @Value("${DEEPSEEK_API_KEY:}") String apiKey) {

        this.mapper = mapper;
        this.apiKey = apiKey;

        this.client = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .build();
    }

    @Override
    public Suggestion suggest(byte[] image, String mediaType) {
        if (image == null || image.length == 0) {
            throw new IllegalArgumentException("图片不能为空");
        }

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("未配置 DeepSeek API Key");
        }

        String type = mediaType == null
                ? ""
                : mediaType.toLowerCase(Locale.ROOT);

        if (!SUPPORTED_TYPES.contains(type)) {
            throw new IllegalArgumentException("不支持的图片格式");
        }

        try {
            String base64 = Base64.getEncoder().encodeToString(image);
            String imageUrl = "data:" + type + ";base64," + base64;

            ObjectNode requestBody = mapper.createObjectNode();
            requestBody.put("model", MODEL);
            requestBody.put("stream", false);
            requestBody.put("temperature", 0.1);

            ObjectNode responseFormat = requestBody.putObject("response_format");
            responseFormat.put("type", "json_object");

            ArrayNode messages = requestBody.putArray("messages");

            ObjectNode systemMessage = messages.addObject();
            systemMessage.put("role", "system");
            systemMessage.put(
                    "content",
                    "你是失物招领图片识别助手。"
                            + "只根据图片识别物品，不要猜测无法确认的信息。"
                            + "返回JSON对象，字段为title、color、description、categoryId。"
                            + "categoryId无法确定时返回null。"
                            + "不要返回Markdown或其他说明。"
            );

            ObjectNode userMessage = messages.addObject();
            userMessage.put("role", "user");

            ArrayNode content = userMessage.putArray("content");

            ObjectNode textPart = content.addObject();
            textPart.put("type", "text");
            textPart.put("text", "请识别图片中的物品并给出简洁建议。");

            ObjectNode imagePart = content.addObject();
            imagePart.put("type", "image_url");

            ObjectNode imageUrlNode = imagePart.putObject("image_url");
            imageUrlNode.put("url", imageUrl);
            imageUrlNode.put("detail", "low");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .timeout(TIMEOUT)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            mapper.writeValueAsString(requestBody)))
                    .build();

            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "DeepSeek识别失败，状态码：" + response.statusCode()
                );
            }

            JsonNode root = mapper.readTree(response.body());
            JsonNode choices = root.path("choices");

            if (!choices.isArray() || choices.isEmpty()) {
                throw new IllegalStateException("DeepSeek未返回识别结果");
            }

            String result = choices.get(0)
                    .path("message")
                    .path("content")
                    .asText("");

            if (result.isBlank()) {
                throw new IllegalStateException("识别结果为空");
            }

            JsonNode data = mapper.readTree(result);

            String title = clean(data.path("title").asText(""), 60);
            String color = clean(data.path("color").asText(""), 30);
            String description = clean(
                    data.path("description").asText(""), 200
            );

            Integer categoryId = data.path("categoryId").canConvertToInt()
                    ? data.path("categoryId").asInt()
                    : null;

            return new Suggestion(title, color, description, categoryId);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("图片识别已中断", e);
        } catch (Exception e) {
            if (e instanceof IllegalArgumentException
                    || e instanceof IllegalStateException) {
                throw (RuntimeException) e;
            }
            throw new IllegalStateException("图片识别调用失败", e);
        }
    }

    private String clean(String value, int maxLength) {
        if (value == null) {
            return "";
        }

        String result = value.trim();
        return result.length() > maxLength
                ? result.substring(0, maxLength)
                : result;
    }
}
