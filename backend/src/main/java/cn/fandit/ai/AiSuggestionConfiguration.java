package cn.fandit.ai;

import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/** 未配置 AI 服务时保留手动发布流程，并统一 AI 请求超时。 */
@Configuration
public class AiSuggestionConfiguration {

    @Bean
    SafeFeatureSuggestionService safeFeatureSuggestionService(
            ObjectProvider<FeatureExtractor> extractorProvider) {
        return new SafeFeatureSuggestionService(extractorProvider.getIfAvailable());
    }

    /**
     * DeepSeek HTTP 连接超时和响应读取超时均为 12 秒。
     * 通过 Spring Boot 注入的 RestClient.Builder 生效。
     */
    @Bean
    RestClientCustomizer deepSeekTimeoutCustomizer() {
        return builder -> {
            SimpleClientHttpRequestFactory factory =
                    new SimpleClientHttpRequestFactory();

            factory.setConnectTimeout(Duration.ofSeconds(12));
            factory.setReadTimeout(Duration.ofSeconds(12));

            builder.requestFactory(factory);
        };
    }
}