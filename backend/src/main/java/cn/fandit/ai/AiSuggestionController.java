package cn.fandit.ai;

import cn.fandit.file.ImageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 提供经用户授权的图片特征建议。 */
@RestController
@RequestMapping("/api/ai")
public class AiSuggestionController {
    private final ImageService images;
    private final SafeFeatureSuggestionService suggestions;

    public AiSuggestionController(
            ImageService images, SafeFeatureSuggestionService suggestions) {
        this.images = images;
        this.suggestions = suggestions;
    }

    public record SuggestionRequest(
            @NotNull UUID imageId,
            @AssertTrue(message = "请先同意将图片发送给 DeepSeek 识别") boolean consent) {}

    public record SuggestionResponse(
            boolean available,
            FeatureExtractor.Suggestion suggestion,
            String message) {}

    @PostMapping("/suggestions")
    public SuggestionResponse suggest(@Valid @RequestBody SuggestionRequest request) {
        if (request.imageId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少图片编号");
        }

        // readOwn 会校验图片归属，禁止读取其他用户的图片。
        byte[] image = images.readOwn(request.imageId());
        return suggestions.suggest(image, "image/jpeg")
                .map(value -> new SuggestionResponse(true, value, "识别完成，请核对并自行编辑"))
                .orElseGet(() -> new SuggestionResponse(false, null, "识别暂不可用，请手动填写"));
    }
}
