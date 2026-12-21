package cn.fandit.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fandit_ai_authorization_test;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class AiSuggestionAuthorizationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @MockitoSpyBean
    SafeFeatureSuggestionService suggestions;

    private byte[] png() throws Exception {
        BufferedImage image = new BufferedImage(
            2, 2, BufferedImage.TYPE_INT_RGB
        );
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    @Test
    void rejectsRequestWithoutUserConsent() throws Exception {
        String body = """
            {
              "imageId": "%s",
              "consent": false
            }
            """.formatted(UUID.randomUUID());

        mvc.perform(post("/api/ai/suggestions")
                .header("X-Demo-User", "1")
                .contentType(APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestions);
    }

    @Test
    void rejectsAnotherUsersImage() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "test.png",
            "image/png",
            png()
        );

        String uploadBody = mvc.perform(
                multipart("/api/files/upload")
                    .file(file)
                    .header("X-Demo-User", "1")
            )
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        String imageId = json.readTree(uploadBody)
            .get("id")
            .asText();

        String body = """
            {
              "imageId": "%s",
              "consent": true
            }
            """.formatted(imageId);

        try {
            mvc.perform(post("/api/ai/suggestions")
                    .header("X-Demo-User", "2")
                    .contentType(APPLICATION_JSON)
                    .content(body))
                .andExpect(status().isNotFound());

            verifyNoInteractions(suggestions);
        } finally {
            // 使用图片所有者身份清理本测试上传的临时图片。
            mvc.perform(delete("/api/files/" + imageId)
                    .header("X-Demo-User", "1"))
                .andExpect(status().isNoContent());
        }
    }
}