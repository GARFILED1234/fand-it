package cn.fandit.file;

import cn.fandit.auth.Sessions;
import cn.fandit.user.CurrentUser.Profile;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class ImageTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Sessions sessions;
    @Autowired JdbcTemplate db;
    @Autowired ImageStore store;
    @Autowired ImageService images;
    @Autowired TransactionTemplate tx;
    private static final String AUTH = "Authorization";
    private static final String UPLOAD = "/api/files/upload";

    private String token(int id) {
        return "Bearer " + sessions.start(new Profile(id, null,"test","USER")).token();
    }

    private byte[] picture(String format, int width) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, 12, BufferedImage.TYPE_INT_RGB), format, bytes);
        return bytes.toByteArray();
    }

    private MockMultipartFile png() throws Exception {
        return new MockMultipartFile("file", "测试.png", "image/png", picture("png", 2400));
    }

    private UUID upload(String auth) throws Exception {
        String body = mvc.perform(multipart(UPLOAD).file(png()).header(AUTH,auth))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.expiresAt").exists())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(body).get("id").asText());
    }

    private ResultActions publish(String auth, UUID key) throws Exception {
        return mvc.perform(post("/api/items").header(AUTH,auth).contentType("application/json")
                .content("""
                {"kind":"FOUND","title":"测试图片","categoryId":2,"locationId":1,
                "color":"红色","description":"测试图片关联","eventDate":"2025-01-01","imageId":"%s"}
                """.formatted(key)));
    }

    @org.springframework.transaction.annotation.Transactional
    @Test void suggestionsRequireConsentAndCurrentOwnDraft() throws Exception {
        String owner = token(1), other = token(2);
        UUID key = upload(owner);
        String path = "/api/ai/suggestions";
        String body = json.writeValueAsString(java.util.Map.of("imageId", key, "consent", true));
        mvc.perform(post(path).contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header(AUTH, owner).contentType("application/json").content(body.replace("true","false")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(path).header(AUTH, other).contentType("application/json").content(body))
                .andExpect(status().isNotFound());
        mvc.perform(post(path).header(AUTH, owner).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
        age(key);
        mvc.perform(post(path).header(AUTH, owner).contentType("application/json").content(body))
                .andExpect(status().isNotFound());
        UUID next = upload(owner);
        body = body.replace(key.toString(),next.toString());
        publish(owner, next).andExpect(status().isCreated());
        mvc.perform(post(path).header(AUTH, owner).contentType("application/json").content(body))
                .andExpect(status().isNotFound());
    }

    @Test void validatesTypeSizeAndContent() throws Exception {
        String auth = token(1);
        mvc.perform(multipart(UPLOAD).file(png())).andExpect(status().isUnauthorized());
        mvc.perform(multipart(UPLOAD).file(png()).file(png()).header(AUTH,auth)).andExpect(status().isBadRequest());
        for (var file : new MockMultipartFile[]{
                new MockMultipartFile("file","x.png","image/png","text".getBytes()),
                new MockMultipartFile("file","x.jpg","image/jpeg",picture("png", 4)),
                new MockMultipartFile("file","x.png","image/jpeg",picture("png", 4)),
                new MockMultipartFile("file","x.svg","image/svg+xml","<svg/>".getBytes())}) {
            mvc.perform(multipart(UPLOAD).file(file).header(AUTH,auth)).andExpect(status().isUnsupportedMediaType());
        }
        for (byte[] bytes : new byte[][]{new byte[0], java.util.Arrays.copyOf(png().getBytes(), 35)}) {
            mvc.perform(multipart(UPLOAD).file(new MockMultipartFile("file","x.png","image/png",bytes))
                    .header(AUTH,auth)).andExpect(status().isBadRequest());
        }
        for (byte[] bytes : new byte[][]{new byte[5242881], picture("png", 8193)}) {
            mvc.perform(multipart(UPLOAD).file(new MockMultipartFile("file","x.png","image/png",bytes))
                    .header(AUTH,auth)).andExpect(status().isPayloadTooLarge());
        }
        assertNotNull(ImageIO.read(new ByteArrayInputStream(ImageCodec.normalize(
                new MockMultipartFile("file","sample.JPG","image/jpeg",picture("jpeg", 32))))));
    }

    @Test void ownDraftOnlyAndPhysicalDeletion() throws Exception {
        String owner = token(1), other = token(2);
        UUID a = upload(owner), b = upload(owner);
        assertNotEquals(a,b);
        assertTrue(Files.exists(store.path(a)));
        String url = "/api/files/" + a;
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).header(AUTH,other)).andExpect(status().isNotFound());
        mvc.perform(delete(url).header(AUTH,other)).andExpect(status().isNotFound());
        byte[] normalized = mvc.perform(get(url).header(AUTH,owner)).andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg")).andReturn().getResponse().getContentAsByteArray();
        assertEquals(1600,ImageIO.read(new ByteArrayInputStream(normalized)).getWidth());
        mvc.perform(delete(url).header(AUTH,owner)).andExpect(status().isNoContent());
        assertFalse(Files.exists(store.path(a)));
        mvc.perform(delete("/api/files/"+b).header(AUTH,owner)).andExpect(status().isNoContent());
    }

    @Test void associationIsAtomicAndSingleUse() throws Exception {
        String owner = token(1), other = token(2);
        UUID key = upload(owner);
        int before = db.queryForObject("SELECT COUNT(*) FROM item", Integer.class);
        publish(other,key).andExpect(status().isConflict());
        String result = publish(owner,key).andExpect(status().isCreated()).andExpect(jsonPath("$.hasImage").value(true))
                .andExpect(jsonPath("$.storageKey").doesNotExist()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(result).get("id").asLong();
        publish(owner,key).andExpect(status().isConflict());
        assertEquals(before + 1, db.queryForObject("SELECT COUNT(*) FROM item",Integer.class));
        mvc.perform(delete("/api/files/"+key).header(AUTH,owner)).andExpect(status().isNotFound());
        age(key);
        images.expireDrafts();
        mvc.perform(get("/api/items/"+id+"/image")).andExpect(status().isOk())
                .andExpect(content().bytes(Files.readAllBytes(store.path(key))));
        mvc.perform(get("/api/items/1/image")).andExpect(status().isNotFound());
    }

    private void age(UUID key) {
        db.update("UPDATE item_image SET uploaded_at=0 WHERE storage_key=?", key.toString());
    }

    @Test void staleDraftAndRollbackCleanup() throws Exception {
        String owner = token(1);
        UUID expired = upload(owner);
        age(expired);
        mvc.perform(get("/api/files/"+expired).header(AUTH,owner)).andExpect(status().isNotFound());
        publish(owner,expired).andExpect(status().isConflict());
        images.expireDrafts();
        assertFalse(Files.exists(store.path(expired)));
        UUID aborted = tx.execute(transaction -> {
            transaction.setRollbackOnly();
            try { return upload(owner); }
            catch (Exception e) { throw new AssertionError(e); }
        });
        assertFalse(Files.exists(store.path(aborted)));
    }

    @org.springframework.transaction.annotation.Transactional
    @Test void hiddenImageCannotBeFetchedByOldPublicUrl() throws Exception {
        String owner = token(1);
        var response = publish(owner,upload(owner)).andExpect(status().isCreated()).andReturn().getResponse();
        long id = json.readTree(response.getContentAsByteArray()).get("id").asLong();
        String path = "/api/items/"+id+"/image";
        mvc.perform(get(path)).andExpect(status().isOk());
        db.update("UPDATE item SET status='HIDDEN' WHERE id=?",id);
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }
}
