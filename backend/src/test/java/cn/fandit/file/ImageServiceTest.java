package cn.fandit.file;

import cn.fandit.user.DemoIdentity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ImageServiceTest {

    @Mock
    private ImageMapper images;

    @Mock
    private DemoIdentity actor;

    @TempDir
    Path tempDir;

    private ImageStore store;
    private ImageService service;

    @BeforeEach
    void setUp() {
        store = new ImageStore(tempDir.toString());
        service = new ImageService(images, store, actor);

        lenient().when(actor.id()).thenReturn(7L);
        lenient().when(images.expiredStorageKeys()).thenReturn(List.of());
        lenient().when(images.deleteExpired()).thenReturn(0);
    }

    private byte[] pngImage() throws Exception {
        BufferedImage image = new BufferedImage(
                16, 16, BufferedImage.TYPE_INT_RGB);

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, "png", output));
        return output.toByteArray();
    }

    @Test
    void uploadsValidPngAndStoresNormalizedJpeg() throws Exception {
        byte[] png = pngImage();

        when(images.insert(
                anyString(),
                eq(7L),
                anyString(),
                eq("image/jpeg"),
                any(LocalDateTime.class)
        )).thenReturn(1);

        UUID id = service.upload(new MockMultipartFile(
                "file", "photo.png", "image/png", png));

        Path saved = tempDir.resolve(id + ".jpg");

        assertTrue(Files.exists(saved));
        assertNotNull(ImageIO.read(saved.toFile()));

        byte[] stored = Files.readAllBytes(saved);
        assertTrue(stored.length > 0);

        assertEquals((byte) 0xFF, stored[0]);
        assertEquals((byte) 0xD8, stored[1]);
        assertEquals((byte) 0xFF, stored[2]);

        verify(images).insert(
                eq(id.toString()),
                eq(7L),
                eq(id + ".jpg"),
                eq("image/jpeg"),
                any(LocalDateTime.class)
        );
    }

    @Test
    void rejectsTextFileEvenWhenMimeTypeClaimsToBeImage() {
        byte[] text = "this is not an image".getBytes();

        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.png", "image/png", text);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(file)
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(images, never()).insert(
                anyString(), anyLong(), anyString(),
                anyString(), any(LocalDateTime.class));
    }

    @Test
    void rejectsCorruptedImageBytes() {
        byte[] corrupted = new byte[]{
                (byte) 0x89, 'P', 'N', 'G', 0, 1, 2, 3
        };

        MockMultipartFile file = new MockMultipartFile(
                "file", "broken.png", "image/png", corrupted);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(file)
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(images, never()).insert(
                anyString(), anyLong(), anyString(),
                anyString(), any(LocalDateTime.class));
    }

    @Test
    void rejectsFileLargerThanFiveMegabytes() {
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];

        MockMultipartFile file = new MockMultipartFile(
                "file", "large.png", "image/png", oversized);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(file)
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(images, never()).insert(
                anyString(), anyLong(), anyString(),
                anyString(), any(LocalDateTime.class));
    }

    @Test
    void refusesToReadAnotherUsersTemporaryImage() {
        UUID imageId = UUID.randomUUID();

        when(images.temporary(imageId.toString(), 7L))
                .thenReturn(null);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.readOwn(imageId)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(images).temporary(imageId.toString(), 7L);
    }
}