
package cn.fandit.ai;

import cn.fandit.file.ImageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * E：AI 图片识别接口。
 * 仅返回物品信息建议，不自动发布物品。
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final FeatureExtractor extractor;
    private final ImageService images;

    public AiController(
            FeatureExtractor extractor,
            ImageService images) {
        this.extractor = extractor;
        this.images = images;
    }

    /**
     * 图片识别请求。
     *
     * @param imageId 已上传图片的 UUID
     * @param consent 用户是否明确同意 AI 图片识别
     */
    public record SuggestionRequest(
            @NotNull UUID imageId,
            boolean consent
    ) {}

    /**
     * 根据用户上传的图片生成物品特征建议。
     */
    @PostMapping(
            value = "/suggestions",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public FeatureExtractor.Suggestion suggest(
            @Valid @RequestBody SuggestionRequest request) {

        // 未明确同意时，不读取图片、不调用 AI
        if (!request.consent()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "请先确认同意图片识别"
            );
        }

        // 只能读取当前登录用户自己的图片
        byte[] image = images.readOwn(request.imageId());

        // 图片服务已将上传图片归一化为 JPEG
        return extractor.suggest(
                image,
                MediaType.IMAGE_JPEG_VALUE
        );
    }
}
