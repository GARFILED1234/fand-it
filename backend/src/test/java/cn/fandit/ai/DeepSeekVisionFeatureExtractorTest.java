package cn.fandit.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** 验证 DeepSeek 请求格式和结果解析，不调用真实 API。 */
class DeepSeekVisionFeatureExtractorTest {

    @Test
    void sendsImageAndParsesSuggestion() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        DeepSeekVisionFeatureExtractor extractor = new DeepSeekVisionFeatureExtractor(
                builder, new ObjectMapper(), "test-key",
                "https://api.deepseek.com", "deepseek-flash");

        server.expect(requestTo("https://api.deepseek.com/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "data:image/jpeg;base64,AQID")))
                .andRespond(withSuccess("""
                        {
                          "choices": [{
                            "message": {
                              "content": "{\\"title\\":\\"白色耳机\\",\\"color\\":\\"白色\\",\\"description\\":\\"带充电盒\\",\\"categoryId\\":1}"
                            }
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        FeatureExtractor.Suggestion result =
                extractor.suggest(new byte[]{1, 2, 3}, "image/jpeg");

        assertEquals("白色耳机", result.title());
        assertEquals("白色", result.color());
        assertEquals("带充电盒", result.description());
        assertEquals(1, result.categoryId());
        server.verify();
    }
}
