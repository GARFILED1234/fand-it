package cn.fandit.ai;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 未配置 AI 服务时，保留手动发布流程。 */
@Configuration
public class AiSuggestionConfiguration {
    @Bean
    SafeFeatureSuggestionService safeFeatureSuggestionService(
            ObjectProvider<FeatureExtractor> extractorProvider) {
        return new SafeFeatureSuggestionService(extractorProvider.getIfAvailable());
    }
}
