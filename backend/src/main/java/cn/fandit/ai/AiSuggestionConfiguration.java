package cn.fandit.ai;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 未配置 AI 服务时，保留手动发布流程。 */
@Configuration
public class AiSuggestionConfiguration {
    @Bean
    @ConditionalOnProperty(prefix="fandit.ai.deepseek", name="enabled", havingValue="true")
    FeatureExtractor visionExtractor(RestClient.Builder builder, ObjectMapper mapper,
            @Value("${fandit.ai.deepseek.api-key:${DEEPSEEK_API_KEY:}}") String apiKey,
            @Value("${fandit.ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${fandit.ai.deepseek.model:deepseek-flash}") String model) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(9));
        return new DeepSeekVisionFeatureExtractor(builder.requestFactory(factory), mapper, apiKey, baseUrl, model);
    }

    @Bean
    SafeFeatureSuggestionService safeFeatureSuggestionService(
            ObjectProvider<FeatureExtractor> extractorProvider) {
        return new SafeFeatureSuggestionService(extractorProvider.getIfAvailable());
    }
}
